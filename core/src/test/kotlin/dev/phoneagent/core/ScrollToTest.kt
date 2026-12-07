package dev.phoneagent.core

import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.pack.validate
import dev.phoneagent.core.run.Device
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.Box
import dev.phoneagent.core.run.Outcome
import dev.phoneagent.core.run.Runner
import dev.phoneagent.core.run.UiNode
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ScrollToTest {
    private val missing = Frame("p", null)
    private val visible = Frame("p", UiNode(id = "accountUserAvatarView", bounds = Box(20, 20, 120, 120)))
    private fun pack() = Packs.parse("""{
        "schemaVersion":1,"id":"t","requires":["p"],"steps":[{
            "do":"scrollTo","target":{"intent":"avatar","find":[{"id":"accountUserAvatarView"}]},
            "with":{"from":[540,1600],"to":[540,1150],"ms":250},
            "max":8,"timeoutMs":3000,"ifMissing":"missing {task.id}"
        }]
    }""")

    @Test
    fun `visible target succeeds without swiping`() {
        val device = FakeDevice(visible)
        val result = Runner(device).run(pack())
        assertTrue(result.ok, result.reason)
        assertEquals(emptyList(), device.actions)
        assertEquals("scrollTo", result.steps.single().action)
        assertEquals(0, result.steps.single().attempts)
    }

    @Test
    fun `target below screen keeps swiping until visible`() {
        val below = Frame("p", UiNode(id = "accountUserAvatarView", bounds = Box(20, 2500, 120, 2600)))
        val device = FakeDevice(below, below, visible)
        val result = Runner(device).run(pack())
        assertTrue(result.ok, result.reason)
        assertEquals(listOf("swipe", "swipe"), device.actions)
        assertEquals(Outcome.SUCCESS, result.steps.single().outcome)
        assertEquals(2, result.steps.single().attempts)
        assertEquals(600L, device.nowMs())
    }

    @Test
    fun `target on third find stops after two swipes`() {
        val device = FakeDevice(missing, missing, visible)
        val result = Runner(device).run(pack())
        assertTrue(result.ok, result.reason)
        assertEquals(listOf("swipe", "swipe"), device.actions)
        assertEquals(Outcome.SUCCESS, result.steps.single().outcome)
        assertEquals(2, result.steps.single().attempts)
        assertEquals(600L, device.nowMs())
    }

    @Test
    fun `absent target fails once after max swipes with filled message`() {
        val device = FakeDevice(missing)
        val result = Runner(device, initial = mapOf("task" to kotlinx.serialization.json.buildJsonObject {
            put("id", JsonPrimitive("42"))
        })).run(pack())
        assertEquals(List(8) { "swipe" }, device.actions)
        assertEquals(Outcome.MISSING, result.steps.single().outcome)
        assertEquals(8, result.steps.single().attempts)
        assertTrue(result.reason!!.contains("missing 42"), result.reason)
        assertEquals(2400L, device.nowMs())
    }

    @Test
    fun `validator requires target valid swipe arguments and positive max`() {
        val valid = pack()
        val step = valid.steps.single()
        assertEquals(emptyList(), validate(valid))
        for (bad in listOf(
            step.copy(target = null), step.copy(max = null), step.copy(max = 0), step.copy(max = -1),
            step.copy(with = step.with - "from"), step.copy(with = step.with - "to"),
            step.copy(with = step.with + ("ms" to JsonPrimitive(0))),
            step.copy(with = step.with + ("extra" to JsonPrimitive(1))),
        )) assertTrue(validate(valid.copy(steps = listOf(bad))).isNotEmpty(), bad.toString())
    }

    @Test
    fun `minImages scrolls in small steps until blank ImageView count reaches N`() {
        val pack = Packs.parse("""{
            "schemaVersion":1,"id":"t","requires":["p"],"steps":[
                {"do":"scrollTo","target":{"minImages":2},"timeoutMs":8000}
            ]
        }""")
        assertEquals(emptyList(), validate(pack))

        val zeroBlankImages = Frame("p", UiNode(children = listOf(
            UiNode(className = "android.widget.ImageView", desc = "返回"),
            UiNode(className = "android.widget.ImageView", text = "标签"),
            UiNode(className = "android.view.ViewGroup"),
            UiNode(className = "android.widget.TextView"),
        )))
        val oneBlankImage = Frame("p", UiNode(children = listOf(
            UiNode(className = "android.widget.ImageView"),
            UiNode(className = "android.widget.ImageView", desc = "表情"),
        )))
        val twoBlankImages = Frame("p", UiNode(children = listOf(
            UiNode(className = "android.widget.ImageView", text = "", desc = ""),
            UiNode(className = "android.view.ViewGroup", children = listOf(
                UiNode(className = "androidx.appcompat.widget.AppCompatImageView"),
            )),
        )))
        val overscrolled = Frame("p", null)

        val swipes = mutableListOf<Pair<Box, Box>>()
        val fake = FakeDevice(zeroBlankImages, oneBlankImage, twoBlankImages, overscrolled)
        val device = object : Device by fake {
            override fun swipe(from: Box, to: Box, durationMs: Long): Boolean {
                swipes += from to to
                return fake.swipe(from, to, durationMs)
            }
        }
        val result = Runner(device).run(pack)
        assertTrue(result.ok, result.reason)
        assertEquals(Outcome.SUCCESS, result.steps.single().outcome)
        assertEquals(2, result.steps.single().attempts)
        assertEquals(listOf("swipe", "swipe"), fake.actions)
        // Default 1/4-screen downward step on 1080x2400: (540, 1800) -> (540, 1200).
        assertEquals(List(2) { Box(540, 1800, 541, 1801) to Box(540, 1200, 541, 1201) }, swipes)

        // Already >= N on the first frame succeeds without scrolling.
        val noScrollDevice = FakeDevice(twoBlankImages)
        val immediate = Runner(noScrollDevice).run(pack)
        assertTrue(immediate.ok, immediate.reason)
        assertEquals(0, immediate.steps.single().attempts)
        assertEquals(emptyList(), noScrollDevice.actions)
    }

    @Test
    fun `minImages fails when step limit or timeout is exceeded`() {
        val oneBlankImage = Frame("p", UiNode(children = listOf(
            UiNode(className = "android.widget.ImageView"),
        )))

        val byMax = Packs.parse("""{
            "schemaVersion":1,"id":"t","requires":["p"],"steps":[
                {"do":"scrollTo","target":{"minImages":2},"max":3,"timeoutMs":8000}
            ]
        }""")
        assertEquals(emptyList(), validate(byMax))
        val maxDevice = FakeDevice(oneBlankImage)
        val maxResult = Runner(maxDevice).run(byMax)
        assertFalse(maxResult.ok)
        assertEquals(Outcome.MISSING, maxResult.steps.single().outcome)
        assertEquals(3, maxResult.steps.single().attempts)
        assertEquals(List(3) { "swipe" }, maxDevice.actions)

        val byTimeout = Packs.parse("""{
            "schemaVersion":1,"id":"t","requires":["p"],"steps":[
                {"do":"scrollTo","target":{"minImages":2},"timeoutMs":700}
            ]
        }""")
        assertEquals(emptyList(), validate(byTimeout))
        val timeoutDevice = FakeDevice(oneBlankImage)
        val timeoutResult = Runner(timeoutDevice).run(byTimeout)
        assertFalse(timeoutResult.ok)
        assertEquals(Outcome.MISSING, timeoutResult.steps.single().outcome)
        assertEquals(3, timeoutResult.steps.single().attempts)
        assertEquals(700L, timeoutDevice.nowMs())
    }

    @Test
    fun `validator enforces positive minImages scrollTo-only usage and mutual exclusion with find`() {
        fun parseStep(stepJson: String) = Packs.parse("""{"schemaVersion":1,"id":"t","requires":["p"],"steps":[$stepJson]}""")

        assertEquals(emptyList(), validate(parseStep("""{"do":"scrollTo","target":{"minImages":1},"timeoutMs":8000}""")))
        assertEquals(emptyList(), validate(parseStep(
            """{"do":"scrollTo","target":{"intent":"头像","minImages":2},"with":{"from":[0.5,0.72],"to":[0.5,0.57],"ms":400,"unit":"fraction"},"max":12,"timeoutMs":8000}""",
        )))

        for (bad in listOf(
            """{"do":"scrollTo","target":{"minImages":0},"timeoutMs":8000}""",
            """{"do":"scrollTo","target":{"minImages":-2},"timeoutMs":8000}""",
            """{"do":"scrollTo","target":{"minImages":2,"find":[{"id":"avatar"}]},"timeoutMs":8000}""",
            """{"do":"scrollTo","target":{"minImages":2},"max":0,"timeoutMs":8000}""",
            """{"do":"scrollTo","target":{"minImages":2},"with":{"extra":1},"timeoutMs":8000}""",
            """{"do":"tap","target":{"minImages":2}}""",
            """{"do":"tap","target":{"find":[{"id":"avatar"}]}}""",
        )) assertTrue(validate(parseStep(bad)).isNotEmpty(), bad)
    }
}
