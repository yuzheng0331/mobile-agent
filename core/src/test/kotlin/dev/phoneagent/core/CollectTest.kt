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
private const val RECYCLER = "androidx.recyclerview.widget.RecyclerView"

private fun pack(steps: String) = Packs.parse("""{"schemaVersion":1,"id":"t","requires":["$PKG"],"steps":$steps}""")

private fun recycler(vararg rows: UiNode) = UiNode(className = RECYCLER, bounds = Box(0, 0, 1080, 2400), children = rows.toList())

private fun frame(vararg nodes: UiNode) = Frame(PKG, UiNode(children = nodes.toList()))

private val editText = UiNode(className = "android.widget.EditText", clickable = true, bounds = Box(0, 2400, 1080, 2500))

private const val COLLECT_STEP =
    """{"do":"collect","target":{"intent":"账号行","find":[{"class":"RecyclerView"}]},"save":"accounts"}"""

/** T-012: the `collect` action, reading a container's direct children into `save` as a `JsonArray`. */
class CollectTest {
    @Test
    fun `two rows become an ordered array of their labels`() {
        val device = FakeDevice(frame(recycler(UiNode(text = "acc1"), UiNode(text = "acc2")), editText))
        val p = pack(
            """[
                $COLLECT_STEP,
                {"forEach":"accounts","as":"a","max":5,"body":[
                    {"do":"type","target":{"intent":"输入","find":[{"class":"EditText"}]},"with":{"text":"{a}"}}
                ]}
            ]""",
        )
        assertEquals(emptyList(), validate(p))

        val result = Runner(device).run(p)
        assertTrue(result.ok, result.reason)
        assertEquals(Outcome.SUCCESS, result.steps[0].outcome)
        // The forEach only sees "acc1","acc2" if collect really saved them, in that order.
        assertEquals(listOf("acc1", "acc2"), device.typed)
    }

    @Test
    fun `a row matching exclude is dropped, leaving only acc1`() {
        val device = FakeDevice(frame(recycler(UiNode(text = "acc1"), UiNode(text = "添加或注册新账号")), editText))
        val p = pack(
            """[
                {"do":"collect","target":{"intent":"账号行","find":[{"class":"RecyclerView"}]},
                 "with":{"exclude":["添加或注册"]},"save":"accounts"},
                {"forEach":"accounts","as":"a","max":5,"body":[
                    {"do":"type","target":{"intent":"输入","find":[{"class":"EditText"}]},"with":{"text":"{a}"}}
                ]}
            ]""",
        )
        assertEquals(emptyList(), validate(p))

        val result = Runner(device).run(p)
        assertTrue(result.ok, result.reason)
        assertEquals(listOf("acc1"), device.typed)
    }

    @Test
    fun `an empty container saves an empty array and still succeeds`() {
        val device = FakeDevice(frame(recycler()))
        val p = pack("""[$COLLECT_STEP]""")
        assertEquals(emptyList(), validate(p))

        val result = Runner(device).run(p)
        assertTrue(result.ok, result.reason)
        assertEquals(Outcome.SUCCESS, result.steps.single().outcome)
    }

    @Test
    fun `a missing container reports MISSING and taps nothing`() {
        val device = FakeDevice(frame(UiNode(text = "无关")))
        val p = pack("""[{"do":"collect","target":{"intent":"账号行","find":[{"class":"RecyclerView"}]},"save":"accounts","timeoutMs":200}]""")

        val result = Runner(device).run(p)
        assertEquals(Outcome.MISSING, result.steps.single().outcome)
        assertEquals(emptyList(), device.actions)
    }

    @Test
    fun `validate rejects a missing save, a non-string-array exclude, an unknown with key, and a name other than firstText`() {
        fun problems(step: String) = validate(pack("[$step]"))

        assertEquals(
            1,
            problems("""{"do":"collect","target":{"intent":"账号行","find":[{"class":"RecyclerView"}]}}""").size,
        )
        assertEquals(
            1,
            problems(
                """{"do":"collect","target":{"intent":"账号行","find":[{"class":"RecyclerView"}]},
                    "with":{"exclude":"not-an-array"},"save":"accounts"}""",
            ).size,
        )
        assertEquals(
            1,
            problems(
                """{"do":"collect","target":{"intent":"账号行","find":[{"class":"RecyclerView"}]},
                    "with":{"foo":"bar"},"save":"accounts"}""",
            ).size,
        )
        assertEquals(
            1,
            problems(
                """{"do":"collect","target":{"intent":"账号行","find":[{"class":"RecyclerView"}]},
                    "with":{"name":"lastText"},"save":"accounts"}""",
            ).size,
        )
    }
}
