package dev.phoneagent.core

import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.progress.Progress
import dev.phoneagent.core.progress.ProgressStore
import dev.phoneagent.core.run.Runner
import kotlin.test.Test
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.UiNode
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 进度表接进解释器：`progressGuard` 查、`progressDone` 记。 */
class ProgressGuardTest {
    private val FRAME = Frame("com.example.app", UiNode(text = "x", bounds = dev.phoneagent.core.run.Box(0, 0, 10, 10)))

    private class MemoryStore(var saved: Map<String, String> = emptyMap()) : ProgressStore {
        override fun load(): Map<String, String> = saved
        override fun save(all: Map<String, String>) {
            saved = all
        }
    }

    private fun pack(steps: String) = Packs.parse(
        """{"schemaVersion":1,"id":"t","requires":["com.example.app"],"steps":$steps}"""
    )

    @Test
    fun `a fresh key is not done, and done marks it`() {
        val store = MemoryStore()
        val progress = Progress(store)
        val run = Runner(FakeDevice(FRAME, actionsChangeScreen = false), progress = progress)

        val steps = """[
            {"do":"progressGuard","with":{"platform":"p","account":"a","task":"t"},"save":"d1"},
            {"do":"assert","with":{"expr":"!d1","message":"首次不该算做过"}},
            {"do":"progressDone","with":{"platform":"p","account":"a","task":"t"}},
            {"do":"progressGuard","with":{"platform":"p","account":"a","task":"t"},"save":"d2"},
            {"do":"assert","with":{"expr":"d2","message":"记过之后应该算做过"}}
        ]"""
        val result = run.run(pack(steps))
        assertTrue(result.ok, result.reason)
        assertTrue(store.saved.isNotEmpty(), "store should hold the key")
    }

    @Test
    fun `an already done key is reported before anything happens`() {
        val store = MemoryStore()
        val progress = Progress(store)
        val run = Runner(FakeDevice(FRAME, actionsChangeScreen = false), progress = progress)
        run.run(pack("""[{"do":"progressDone","with":{"platform":"p","account":"a","task":"t"}}]"""))

        val second = Runner(FakeDevice(FRAME, actionsChangeScreen = false), progress = progress)
            .run(pack("""[
                {"do":"progressGuard","with":{"platform":"p","account":"a","task":"t"},"save":"d"},
                {"do":"assert","with":{"expr":"d","message":"第二轮应该看到已做过"}}
            ]"""))
        assertTrue(second.ok, second.reason)
    }

    @Test
    fun `without a progress table the guard says not done`() {
        val run = Runner(FakeDevice(FRAME, actionsChangeScreen = false))
        val result = run.run(pack("""[
            {"do":"progressGuard","with":{"platform":"p","account":"a","task":"t"},"save":"d"},
            {"do":"assert","with":{"expr":"!d","message":"没有进度表时不该当成做过"}}
        ]"""))
        assertTrue(result.ok, result.reason)
        assertFalse(result.ok && false)
    }
}
