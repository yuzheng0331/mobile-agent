package dev.phoneagent.core

import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.run.Http
import dev.phoneagent.core.run.HttpRequest
import dev.phoneagent.core.run.HttpResponse
import dev.phoneagent.core.run.Proof
import dev.phoneagent.core.run.Runner
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Records the taskId [Proof.submit] was called with. */
private class RecordingProof : Proof {
    var seen: String? = null
    override fun submit(taskId: String): Result<String> {
        seen = taskId
        return Result.success("sub-1")
    }
}

/** Replies 200 with [body] to every request and keeps what it sent. */
private class StubHttp(override val userId: String, private val body: String) : Http {
    val sent = mutableListOf<HttpRequest>()
    override fun send(request: HttpRequest) = HttpResponse(200, body).also { sent += request }
}

private const val BASE = "https://backend.example"

/** Runner(initial=...): caller-supplied vars reach steps, but never the built-in `me` (T-017). */
class InitialVarsTest {
    @Test
    fun `an initial var fills a submitProof step's taskId`() {
        val pack = Packs.parse("""{"schemaVersion":1,"id":"t","requires":["$QQ"],"steps":[{"do":"submitProof","with":{"taskId":"{task.id}"}}]}""")
        val proof = RecordingProof()
        val initial = mapOf("task" to buildJsonObject { put("id", "t-1") })
        val result = Runner(FakeDevice(), proof = proof, initial = initial).run(pack)
        assertTrue(result.ok, result.reason)
        assertEquals("t-1", proof.seen)
    }

    @Test
    fun `the built-in me is never overridden by an initial var of the same name`() {
        val pack = Packs.parse(
            """{"schemaVersion":1,"id":"t","requires":["$QQ"],
               "site":{"base":"$BASE","ops":{"ping":{"function":"ping","params":{"uid":"string"},"returns":{"ok":"string"}}}},
               "steps":[{"do":"http","call":"ping","with":{"uid":"{me.id}"}}]}""",
        )
        val http = StubHttp("real-user", """{"ok":"pong"}""")
        val initial = mapOf("me" to buildJsonObject { put("id", "spoofed") })
        val result = Runner(FakeDevice(), http = http, initial = initial).run(pack)
        assertTrue(result.ok, result.reason)
        assertTrue(""""uid":"real-user"""" in http.sent.single().body!!, http.sent.single().body!!)
    }
}
