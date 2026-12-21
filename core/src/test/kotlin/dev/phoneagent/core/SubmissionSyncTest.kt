package dev.phoneagent.core

import dev.phoneagent.core.site.*
import dev.phoneagent.core.progress.ProgressKey
import dev.phoneagent.core.run.*
import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.pack.validate
import kotlinx.serialization.json.*
import kotlin.test.*

class SubmissionSyncTest {
    private fun submission(task: String, platform: String, instance: String, account: String) =
        Submission(task, "https://images.example/user/tasks/$task/${submissionMarker(platform, instance, account)}/image.jpg")

    @Test fun `marker round trips unicode newline and delimiters and ignores legacy or corrupt paths`() {
        val row = submission("task", "小红书", "clone", "账号\n中文|尾巴")
        assertEquals(ProgressKey("小红书", "账号\n中文|尾巴", "task", "clone"), row.progressKey())
        for (path in listOf("https://example/old/image.jpg", "https://example/m-!!!/image.jpg", "https://example/image.jpg?m-abc")) {
            assertNull(Submission("task", path).progressKey())
        }
    }

    @Test fun `server deletion clears marked done flags while preserving local rows and unmarked tasks`() {
        val snapshot = mapOf("小红书|main|甲|task" to "uploaded", "小红书|clone|乙|task" to "uploaded")
        val rows = listOf(ProgressRow("main", "甲", true), ProgressRow("clone", "乙", true))
        val marked = ProgressTaskBlock("task", "标题", 2, 2, rows, emptyList(), "小红书")
        val legacy = marked.copy(taskId = "old")
        val blocks = listOf(marked, legacy)
        assertEquals(blocks, reconcileSubmissionProgress(blocks, snapshot, setOf("task"), null))
        val partial = reconcileSubmissionProgress(blocks, snapshot, setOf("task"), listOf(submission("task", "小红书", "main", "甲")))
        assertEquals(listOf(true, false), partial[0].mainRows.map { it.done })
        assertEquals(1, partial[0].doneCount)
        assertEquals(2, partial[0].totalCount)
        assertEquals(legacy, partial[1])
        val deleted = reconcileSubmissionProgress(blocks, snapshot, setOf("task"), emptyList())[0]
        assertEquals(0, deleted.doneCount)
        assertEquals(rows.map { it.account }, deleted.mainRows.map { it.account })
        assertEquals(0, reconcileSubmissionProgress(blocks, snapshot, setOf("task"), listOf(submission("task", "微信", "main", "甲")))[0].doneCount)
    }

    @Test fun `carrier completion requires matching instance and real local account`() {
        val block = ProgressTaskBlock("task", "标题", 1, 1, emptyList(), listOf(ProgressRow("carrier:x", "槽位名", true)), "小红书")
        val snapshot = mapOf("小红书|carrier:x|真实账号|task" to "uploaded")
        fun count(account: String) = reconcileSubmissionProgress(listOf(block), snapshot, setOf("task"), listOf(submission("task", "小红书", "carrier:x", account))).single().doneCount
        assertEquals(1, count("真实账号"))
        assertEquals(0, count("其他账号"))
    }

    @Test fun `submissions uses authenticated user filter and parses response failures`() {
        var request: HttpRequest? = null
        var response = HttpResponse(200, """[{"task_id":"t","image_path":"path"}]""")
        val client = Client("https://site", "example", { request = it; response }, "anon")
        val session = Session("access", "refresh", "user-id", 10000)
        assertEquals(listOf(Submission("t", "path")), client.submissions(session).getOrThrow())
        assertEquals("https://site/rest/v1/submissions?user_id=eq.user-id&select=task_id,image_path", request!!.url)
        assertEquals("Bearer access", request!!.headers["Authorization"])
        assertEquals("anon", request!!.headers["apikey"])
        response = HttpResponse(403, "denied")
        assertTrue(client.submissions(session).isFailure)
        response = HttpResponse(200, "{}")
        assertTrue(client.submissions(session).isFailure)
    }

    @Test fun `web session round trip and same user adoption persist rotated tokens`() {
        val old = Session("old", "refresh", "uid", 200000)
        val updated = old.copy(accessToken = "new", refreshToken = "rotated", expiresAtMs = 300000)
        assertEquals(updated, parseWebSession(updated.webStorageJson(100000)))
        assertEquals(200, Json.parseToJsonElement(updated.webStorageJson(100000)).jsonObject.getValue("expires_in").jsonPrimitive.int)
        assertNull(parseWebSession("null"))
        assertNull(parseWebSession("{}"))
        var saved: Session? = null
        val store = object : SessionStore {
            override fun load() = saved
            override fun save(session: Session) { saved = session }
        }
        val site = SiteHttp(Client("https://site", "example", { error("unexpected network") }), old, store, { error("unexpected network") })
        site.adopt(updated)
        assertEquals(updated, site.current())
        assertEquals(updated, saved)
        site.adopt(updated.copy(userId = "someone-else"))
        assertEquals(updated, site.current())
    }

    @Test fun `all shipped task proof steps match their progress account and instance`() {
        fun steps(element: JsonElement): List<JsonObject> = when (element) {
            is JsonObject -> listOf(element).filter { it["do"]?.jsonPrimitive?.content == "submitProof" } + element.values.flatMap(::steps)
            is JsonArray -> element.flatMap(::steps)
            else -> emptyList()
        }
        for ((name, accounts) in mapOf("xhs" to listOf("{whoKey}", "{acc}"), "douyin" to List(3) { "{acc}" }, "wechat" to List(3) { "{curId}" })) {
            val file = listOf(java.io.File("../packs/$name-task.json"), java.io.File("packs/$name-task.json")).first { it.isFile }
            val proofSteps = steps(Json.parseToJsonElement(file.readText()))
            assertEquals(accounts, proofSteps.map { it.getValue("with").jsonObject.getValue("account").jsonPrimitive.content })
            assertTrue(proofSteps.all { it.getValue("with").jsonObject.getValue("instance").jsonPrimitive.content == if (name == "douyin") "main" else "{task.inst}" })
        }
    }

    @Test fun `runner fills proof metadata and validator checks optional string types`() {
        val pack = Packs.parse("""{"schemaVersion":1,"id":"test","requires":["$QQ"],"steps":[{"do":"submitProof","with":{"taskId":"t","account":"{account}","instance":"{instance}"}}]}""")
        assertTrue(validate(pack).isEmpty())
        var seen: List<String>? = null
        val proof = object : Proof {
            override fun submit(taskId: String): Result<String> = error("metadata overload expected")
            override fun submit(taskId: String, account: String, instance: String): Result<String> {
                seen = listOf(taskId, account, instance)
                return Result.success("ok")
            }
        }
        assertTrue(Runner(FakeDevice(), proof = proof, initial = mapOf("account" to JsonPrimitive("账号\n中文"), "instance" to JsonPrimitive("clone"))).run(pack).ok)
        assertEquals(listOf("t", "账号\n中文", "clone"), seen)
        val invalid = Packs.parse("""{"schemaVersion":1,"id":"test","requires":["$QQ"],"steps":[{"do":"submitProof","with":{"taskId":"t","account":1,"instance":false}}]}""")
        assertEquals(2, validate(invalid).size)
    }
}
