package dev.phoneagent.core

import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.pack.validate
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.Box
import dev.phoneagent.core.run.Outcome
import dev.phoneagent.core.run.Runner
import dev.phoneagent.core.run.UiNode
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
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
}
