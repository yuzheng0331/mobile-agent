package dev.phoneagent.core

import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.pack.validate
import dev.phoneagent.core.run.Box
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.Outcome
import dev.phoneagent.core.run.Runner
import dev.phoneagent.core.run.UiNode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val PKG = "com.example.app"

private fun editableField(label: String) = UiNode(text = label, clickable = true, bounds = Box(0, 100, 500, 200))

private fun framePkg(vararg nodes: UiNode) = Frame(PKG, UiNode(children = nodes.toList()))

private fun typePack(steps: String) = Packs.parse("""{"schemaVersion":1,"id":"t","requires":["$PKG"],"steps":$steps}""")

class TypeActionTest {
    @Test
    fun `type fills with text's variables before writing, from a real node`() {
        val device = FakeDevice(framePkg(editableField("输入框")))
        val pack = typePack(
            """[
                {"let":{"c":"'世界'"}},
                {"do":"type","target":{"intent":"输入","find":[{"text":"输入框"}]},"with":{"text":"你好 {c}"}}
            ]""",
        )
        val result = Runner(device).run(pack)
        assertTrue(result.ok, result.reason)
        assertEquals(listOf("你好 世界"), device.typed)
    }

    @Test
    fun `a coordinate target from at has no node, so type fails with a reason mentioning coordinates`() {
        val device = FakeDevice(framePkg())
        val pack = typePack(
            """[{"do":"type","target":{"intent":"输入","find":[{"at":{"left":10,"top":10}}]},"with":{"text":"x"},"maxRetry":0}]""",
        )
        val result = Runner(device).run(pack)
        assertEquals(Outcome.ACTION_FAILED, result.steps.single().outcome)
        assertEquals(emptyList(), device.typed)
        assertTrue(result.reason!!.contains("坐标"), result.reason)
    }

    @Test
    fun `validate rejects a type step whose with text is missing`() {
        val pack = typePack("""[{"do":"type","target":{"intent":"输入","find":[{"text":"x"}]}}]""")
        assertEquals(1, validate(pack).size)
    }

    @Test
    fun `validate rejects a type step whose with text is not a string`() {
        val pack = typePack(
            """[{"do":"type","target":{"intent":"输入","find":[{"text":"x"}]},"with":{"text":42}}]""",
        )
        assertEquals(1, validate(pack).size)
    }
}
