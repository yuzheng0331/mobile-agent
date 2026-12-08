package dev.phoneagent.core

import dev.phoneagent.core.ext.Action
import dev.phoneagent.core.ext.Registry
import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.pack.Step
import dev.phoneagent.core.pack.validate
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.Instance
import dev.phoneagent.core.run.InstanceCatalog
import dev.phoneagent.core.run.Outcome
import dev.phoneagent.core.run.Runner
import dev.phoneagent.core.run.UiNode
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InstanceSelectionTest {
    private val main = Instance("main", "本体入口", 0, false)
    private val clone = Instance("u999/entry", "分身入口", 999, true, "entry")
    private val secondClone = Instance("u998/entry", "第二分身", 998, true)

    private fun pack(instance: String? = null) = Packs.parse("""{
        "schemaVersion":1,"id":"instances","requires":["test.app"],"steps":[
            {"do":"launch","app":"test.app","with":{"url":"https://example.test"${instance?.let { ",\"instance\":\"$it\"" } ?: ""}}}
        ]
    }""")

    private class Catalog(private val entries: List<Instance>) : InstanceCatalog {
        val packages = mutableListOf<String>()
        override fun list(packageName: String) = entries.also { packages += packageName }
    }

    private fun run(instance: String?, entries: List<Instance>?, launched: Boolean = true): Pair<dev.phoneagent.core.run.RunResult, List<Step>> {
        val calls = mutableListOf<Step>()
        val registry = Registry(emptyMap(), emptyMap(), mapOf("launch" to Action(false) { _, step, _ ->
            calls += step
            launched
        }))
        val catalog = entries?.let(::Catalog)
        val result = Runner(FakeDevice(Frame("test.app", UiNode())), registry, instances = catalog).run(pack(instance))
        if (catalog != null) assertEquals(listOf("test.app"), catalog.packages)
        return result to calls
    }

    @Test fun `main and default select first main regardless of enumeration order`() {
        for (requested in listOf(null, "main")) {
            val (result, calls) = run(requested, listOf(clone, main, main.copy(label = "另一本体")))
            assertTrue(result.ok)
            assertEquals("main", calls.single().with.getValue("instance").jsonPrimitive.content)
            assertEquals(main.label, calls.single().target?.intent)
            assertNull(result.steps.single().note)
        }
    }

    @Test fun `clone without clone fails before legacy action`() {
        val (result, calls) = run("clone", listOf(main))
        assertFalse(result.ok)
        assertEquals("第 1 步（launch）：无法跑分身，可以只跑本体", result.reason)
        assertEquals(Outcome.ACTION_FAILED, result.steps.single().outcome)
        assertEquals(0, result.steps.single().attempts)
        assertTrue(calls.isEmpty())
    }

    @Test fun `clone selects first clone`() {
        val (result, calls) = run("clone", listOf(main, clone, secondClone))
        assertTrue(result.ok)
        assertEquals("clone", calls.single().with.getValue("instance").jsonPrimitive.content)
        assertEquals(clone.label, calls.single().target?.intent)
    }

    @Test fun `auto prefers main`() {
        val (result, calls) = run("auto", listOf(clone, main))
        assertTrue(result.ok)
        assertEquals("main", calls.single().with.getValue("instance").jsonPrimitive.content)
        assertEquals(main.label, calls.single().target?.intent)
    }

    @Test fun `auto falls back to first clone`() {
        val (result, calls) = run("auto", listOf(clone, secondClone))
        assertTrue(result.ok)
        assertEquals("clone", calls.single().with.getValue("instance").jsonPrimitive.content)
        assertEquals(clone.label, calls.single().target?.intent)
    }

    @Test fun `missing main does not launch clone`() {
        val (result, calls) = run("main", listOf(clone))
        assertFalse(result.ok)
        assertTrue(calls.isEmpty())
    }

    @Test fun `empty or absent catalog delegates unchanged to legacy action`() {
        for (entries in listOf(null, emptyList<Instance>())) {
            for (requested in listOf(null, "main", "clone", "auto")) {
                for (launched in listOf(true, false)) {
                    val (result, calls) = run(requested, entries, launched)
                    assertEquals(launched, result.ok)
                    assertEquals(pack(requested).steps.single(), calls.single())
                }
            }
        }
    }

    @Test fun `selected label appears in failure reason and url is preserved`() {
        val (result, calls) = run("main", listOf(main), launched = false)
        assertTrue(result.reason!!.contains(main.label))
        assertEquals("https://example.test", calls.single().with.getValue("url").jsonPrimitive.content)
        assertNull(result.steps.single().note)
    }

    @Test fun `validator accepts auto and retains invalid value checks`() {
        assertEquals(emptyList(), validate(pack("auto")))
        assertTrue(validate(pack("other")).isNotEmpty())
    }

    @Test fun `template is filled before selection`() {
        val calls = mutableListOf<Step>()
        val registry = Registry(emptyMap(), emptyMap(), mapOf("launch" to Action(false) { _, step, _ ->
            calls += step
            true
        }))
        val result = Runner(FakeDevice(Frame("test.app", UiNode())), registry,
            initial = mapOf("choice" to kotlinx.serialization.json.JsonPrimitive("auto")),
            instances = Catalog(listOf(clone, main))).run(pack("{choice}"))
        assertTrue(result.ok)
        assertEquals(main.label, calls.single().target?.intent)
    }
}
