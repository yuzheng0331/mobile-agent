package dev.phoneagent.core

import dev.phoneagent.core.ext.Action
import dev.phoneagent.core.ext.Builtins
import dev.phoneagent.core.ext.Registry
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

class NeedsTest {
    private fun pack(steps: String, needs: String = """, "needs":["com.b"]""") =
        Packs.parse("""{"schemaVersion":1,"id":"needs","requires":["com.a"]$needs,"steps":$steps}""")

    private fun frame(app: String, text: String = "target") = Frame(app,
        UiNode(text = text, clickable = true, bounds = Box(0, 0, 100, 100)), width = 200, height = 200)

    @Test
    fun `every target action accepts needs and rejects undeclared foreground apps`() {
        for ((name, action) in Builtins.registry.actions.filterValues { it.needsTarget }) {
            var calls = 0
            val registry = Registry(Builtins.registry.finders, Builtins.registry.expectations,
                Builtins.registry.actions + (name to Action(action.needsTarget) { _, _, _ -> calls++; true }),
                Builtins.registry.capabilities)
            val pack = pack("""[{"do":"$name","target":{"intent":"target","find":[{"text":"target"}]},"max":1,"timeoutMs":1}]""")
            val allowed = Runner(FakeDevice(frame("com.b")), registry).run(pack)
            assertTrue(allowed.ok, "$name: ${allowed.reason}")
            assertEquals(Outcome.SUCCESS, allowed.steps.single().outcome, name)
            // scrollTo finds without performing the registered action.
            assertEquals(if (name == "scrollTo") 0 else 1, calls, name)
            calls = 0
            val denied = Runner(FakeDevice(frame("com.c")), registry).run(pack)
            assertTrue(denied.steps.all { it.outcome == Outcome.WRONG_APP }, name)
            assertTrue(denied.steps.isNotEmpty(), name)
            assertEquals(0, calls, name)
        }
    }

    @Test
    fun `omitted needs preserves requires only behavior`() {
        val pack = pack("""[{"do":"tap","target":{"intent":"target","find":[{"text":"target"}]},"timeoutMs":1}]""", needs = "")
        assertTrue(Runner(FakeDevice(frame("com.a"))).run(pack).ok)
        val device = FakeDevice(frame("com.b"))
        assertTrue(Runner(device).run(pack).steps.all { it.outcome == Outcome.WRONG_APP })
        assertTrue(device.actions.isEmpty())
    }

    @Test
    fun `retry after user intervention accepts needs`() {
        val device = FakeDevice(frame("com.c", "blocked"), frame("com.b")).apply { userActsAt = 600 }
        val result = Runner(device).run(pack("""[{"do":"tap","target":{"intent":"target","find":[{"text":"target"}]},"timeoutMs":1}]"""))
        assertTrue(result.ok, result.reason)
        assertEquals(Outcome.SUCCESS, result.steps.last().outcome)
        assertEquals(listOf("tap"), device.actions)
    }

    @Test
    fun `launch recovery can back through needs`() {
        val device = FakeDevice(frame("com.c"), frame("com.b", "intermediate"), frame("com.a", "home"))
        val result = Runner(device).run(pack("""[{"do":"launch","app":"com.a","expect":{"anyText":["home"]},"timeoutMs":1}]"""))
        assertTrue(result.ok, result.reason)
        assertEquals(listOf("launch com.a", "back"), device.actions)
    }

    @Test
    fun `validator accepts packages and existing capabilities but rejects invalid and duplicate needs`() {
        val steps = """[{"do":"back"}]"""
        assertEquals(emptyList(), validate(pack(steps)))
        assertEquals(emptyList(), validate(pack(steps, """, "needs":["ocr","com.b"]""")))
        for (needs in listOf("""["bad"]""", """[""]""", """[" "]""", """["com."]""", """["com..b"]""", """["com.b","com.b"]""", """["ocr","ocr"]""")) {
            assertTrue(validate(pack(steps, """, "needs":$needs""")).isNotEmpty(), needs)
        }
    }
}
