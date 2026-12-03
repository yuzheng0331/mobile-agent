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

private fun pack(steps: String) = Packs.parse("""{"schemaVersion":1,"id":"t","requires":["$PKG"],"steps":$steps}""")

/** T-009: `longestText` finder and the screen step `save` it feeds. All text here is synthetic filler, never a real reply. */
class SaveTextTest {
    private val shortText = "测".repeat(12)
    private val longText = "回".repeat(30)

    @Test
    fun `read saves joined text without pressing or changing the screen`() {
        val frame = Frame(PKG, UiNode(children = listOf(
            UiNode(text = shortText, bounds = Box(0, 0, 200, 50)),
            UiNode(text = longText, bounds = Box(0, 60, 200, 110)),
        )))
        val device = FakeDevice(frame, Frame(PKG, UiNode()))
        val p = pack("""[
            {"do":"read","target":{"intent":"读整段","find":[{"allText":true}]},"save":"reply"},
            {"do":"assert","with":{"expr":"reply == '$shortText\n$longText'"}},
            {"do":"read","target":{"intent":"只读不存","find":[{"text":"$shortText"}]}}
        ]""")
        assertEquals(emptyList(), validate(p))
        assertTrue(validate(pack("""[{"do":"read","save":"reply"}]""")).any { "read needs a target" in it })

        val result = Runner(device).run(p)
        assertTrue(result.ok, result.reason)
        assertEquals(listOf(Outcome.SUCCESS, Outcome.SUCCESS), result.steps.map { it.outcome })
        assertEquals(emptyList(), device.actions)
        assertEquals(frame, device.capture())
        println("read text: reply=$shortText\\n$longText; outcomes=${result.steps.map { it.outcome }}; actions=${device.actions}")
    }

    @Test
    fun `read saves desc when text is empty or absent without pressing`() {
        for (text in listOf("", null)) {
            val device = FakeDevice(Frame(PKG, UiNode(text = text, desc = "账号名")))
            val p = pack("""[
                {"do":"read","target":{"intent":"读描述","find":[{"desc":"账号名"}]},"save":"reply"},
                {"do":"assert","with":{"expr":"reply == '账号名'"}}
            ]""")
            assertEquals(emptyList(), validate(p))
            val result = Runner(device).run(p)
            assertTrue(result.ok, result.reason)
            assertEquals(emptyList(), device.actions)
            println("read desc: text=$text; reply=账号名; outcome=${result.steps.single().outcome}; actions=${device.actions}")
        }
    }

    @Test
    fun `read missing target reports MISSING without pressing`() {
        val device = FakeDevice(Frame(PKG, UiNode()))
        val p = pack("""[
            {"do":"read","target":{"intent":"缺失目标","find":[{"text":"不存在"}]},"save":"reply","timeoutMs":200,"maxRetry":0}
        ]""")
        assertEquals(emptyList(), validate(p))
        val result = Runner(device).run(p)
        assertTrue(!result.ok)
        assertEquals(Outcome.MISSING, result.steps.single().outcome)
        assertEquals(emptyList(), device.actions)
        println("read missing: outcome=${result.steps.single().outcome}; reason=${result.reason}; actions=${device.actions}")
    }

    @Test
    fun `longestText hits the longer node, and save actually reaches a later when branch`() {
        val shortNode = UiNode(text = shortText, bounds = Box(0, 0, 200, 50))
        val longNode = UiNode(text = longText, bounds = Box(0, 60, 200, 110))
        val sendNode = UiNode(text = "发送", clickable = true, bounds = Box(0, 120, 200, 170))
        val frame = Frame(PKG, UiNode(children = listOf(shortNode, longNode, sendNode)))
        val device = FakeDevice(frame, actionsChangeScreen = false)

        val p = pack(
            """[
                {"do":"tap","target":{"intent":"读回复","find":[{"longestText":true}]},"save":"reply"},
                {"when":"reply == '$longText'","then":[
                    {"do":"tap","target":{"intent":"发送","find":[{"text":"发送"}]}}
                ]}
            ]""",
        )
        assertEquals(emptyList(), validate(p)) // save now validates on a screen step, typed as a string

        val result = Runner(device).run(p)
        assertTrue(result.ok, result.reason)
        assertEquals(Box(0, 60, 200, 110), result.steps[0].bounds) // picked the 30-char node, not the 12-char one
        // Both taps happened: the when branch only runs if `reply` really held the 30-char text.
        assertEquals(listOf("tap", "tap"), device.actions)
    }

    @Test
    fun `an EditText's text is never read, even when it is the only (long) text on screen`() {
        val input = UiNode(
            className = "android.widget.EditText", text = longText, bounds = Box(0, 0, 200, 50),
            children = listOf(UiNode(text = longText)), // a placeholder-like child, also skipped
        )
        val frame = Frame(PKG, UiNode(children = listOf(input)))
        val device = FakeDevice(frame)
        val result = Runner(device).run(
            pack("""[{"do":"tap","target":{"intent":"读回复","find":[{"longestText":true}]},"save":"reply","timeoutMs":200}]"""),
        )
        assertEquals(Outcome.MISSING, result.steps.single().outcome)
    }

    @Test
    fun `text shorter than 8 characters doesn't count as a found reply`() {
        val frame = Frame(PKG, UiNode(children = listOf(UiNode(text = "短".repeat(5), bounds = Box(0, 0, 100, 50)))))
        val device = FakeDevice(frame)
        val result = Runner(device).run(
            pack("""[{"do":"tap","target":{"intent":"读回复","find":[{"longestText":true}]},"timeoutMs":200}]"""),
        )
        assertEquals(Outcome.MISSING, result.steps.single().outcome)
    }

    @Test
    fun `save on a coordinate target (no node) fails the step instead of saving nothing`() {
        val frame = Frame(PKG, UiNode())
        val device = FakeDevice(frame)
        val p = pack(
            """[{"do":"tap","target":{"intent":"坐标","find":[{"at":{"left":10,"top":10}}]},"save":"reply","maxRetry":0}]""",
        )
        assertEquals(emptyList(), validate(p))

        val result = Runner(device).run(p)
        assertEquals(Outcome.ACTION_FAILED, result.steps.single().outcome)
        assertTrue(result.reason!!.contains("坐标没有文字可读"), result.reason)
    }
}
