package dev.phoneagent.core

import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.pack.fill
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.Runner
import dev.phoneagent.core.run.UiNode
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RunnerFailureTextTest {
    private val vars = mapOf(
        "task" to buildJsonObject { put("commentAccount", "中文名字") },
        "accounts" to JsonArray(listOf(JsonPrimitive("张三"), JsonPrimitive("李四"))),
    )

    private fun reason(step: String): String {
        val pack = Packs.parse("""{"schemaVersion":1,"id":"failure-text","requires":["test.app"],"steps":[
            {"let":{"current":"task.commentAccount"}},$step
        ]}""")
        return Runner(FakeDevice(Frame("test.app", UiNode())), initial = vars).run(pack).reason!!
    }

    @Test
    fun `ifMissing expands Chinese account and current variables`() {
        val result = reason("""{"do":"tap","target":{"intent":"账号","find":[{"text":"不存在"}]},
            "ifMissing":"{task.commentAccount} 不在账号列表（当前 {current}）","timeoutMs":1}""")
        assertTrue(result.endsWith("中文名字 不在账号列表（当前 中文名字）"), result)
    }

    @Test
    fun `assert and verifyText messages expand Chinese account and current variables`() {
        for (action in listOf("\"do\":\"assert\",\"with\":{\"expr\":\"false\",",
            "\"do\":\"verifyText\",\"timeoutMs\":1,\"with\":{\"text\":\"不存在\",")) {
            assertEquals("中文名字：中文名字", reason("""{$action"message":"{task.commentAccount}：{current}"}}"""))
        }
    }

    @Test
    fun `failure text joins list variables including standalone templates and empty lists`() {
        for (text in listOf("现有 {accounts}", "{accounts}")) {
            val missing = reason("""{"do":"tap","target":{"intent":"账号","find":[{"text":"不存在"}]},
                "ifMissing":"$text","timeoutMs":1}""")
            assertTrue(missing.endsWith(text.replace("{accounts}", "张三/李四")), missing)
            for (action in listOf("\"do\":\"assert\",\"with\":{\"expr\":\"false\",",
                "\"do\":\"verifyText\",\"timeoutMs\":1,\"with\":{\"text\":\"不存在\",")) {
                assertEquals(text.replace("{accounts}", "张三/李四"), reason("""{$action"message":"$text"}}"""))
            }
        }
        assertEquals(JsonPrimitive("现有 "), fill(JsonPrimitive("现有 {accounts}"), mapOf("accounts" to JsonArray(emptyList()))))
    }

    @Test
    fun `fill preserves scalar types and does not expand substituted values twice`() {
        val values = mapOf("number" to JsonPrimitive(42), "flag" to JsonPrimitive(false), "name" to JsonPrimitive("{number}"))
        assertEquals(JsonPrimitive(42), fill(JsonPrimitive("{number}"), values))
        assertEquals(JsonPrimitive(false), fill(JsonPrimitive("{flag}"), values))
        assertEquals(JsonPrimitive("42/false"), fill(JsonPrimitive("{number}/{flag}"), values))
        assertEquals(JsonPrimitive("{number}"), fill(JsonPrimitive("{name}"), values))
    }
}
