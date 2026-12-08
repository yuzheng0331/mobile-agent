package dev.phoneagent.core

import dev.phoneagent.core.ext.Action
import dev.phoneagent.core.ext.Builtins
import dev.phoneagent.core.ext.Registry
import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.pack.Step
import dev.phoneagent.core.pack.validate
import dev.phoneagent.core.run.Device
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.Instance
import dev.phoneagent.core.run.InstanceCatalog
import dev.phoneagent.core.run.Outcome
import dev.phoneagent.core.run.RunResult
import dev.phoneagent.core.run.Runner
import dev.phoneagent.core.run.UiNode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InstanceSelectionTest {
    private val main = Instance("main", "本体入口", 0, false, "test.MainActivity")
    private val clone = Instance("u999/entry", "分身入口", 999, true, "entry")
    private val secondClone = Instance("u998/entry", "第二分身", 998, true, "entry2")

    private data class DirectCall(val pkg: String, val instance: Instance, val url: String?)
    private data class OutcomeSpy(val result: RunResult, val legacyCalls: List<Step>, val directCalls: List<DirectCall>)

    private fun pack(instance: String? = null) = Packs.parse("""{
        "schemaVersion":1,"id":"instances","requires":["test.app"],"steps":[
            {"do":"launch","app":"test.app","with":{"url":"https://example.test"${instance?.let { ",\"instance\":\"$it\"" } ?: ""}}}
        ]
    }""")

    private class Catalog(
        private val entries: List<Instance> = emptyList(),
        private val error: Throwable? = null,
    ) : InstanceCatalog {
        val packages = mutableListOf<String>()
        override fun list(packageName: String): List<Instance> {
            packages += packageName
            error?.let { throw it }
            return entries
        }
    }

    private fun run(
        instance: String?,
        catalog: Catalog?,
        launched: Boolean = true,
        directLaunched: Boolean = launched,
    ): OutcomeSpy {
        val legacyCalls = mutableListOf<Step>()
        val directCalls = mutableListOf<DirectCall>()
        val registry = Registry(emptyMap(), emptyMap(), mapOf("launch" to Action(false) { _, step, _ ->
            legacyCalls += step
            launched
        }))
        val base = FakeDevice(Frame("test.app", UiNode()))
        val device = object : Device by base {
            override fun launchInstance(pkg: String, instance: Instance, url: String?): Boolean {
                directCalls += DirectCall(pkg, instance, url)
                return directLaunched
            }
        }
        val result = Runner(device, registry, instances = catalog).run(pack(instance))
        if (catalog != null) assertEquals(listOf("test.app"), catalog.packages)
        return OutcomeSpy(result, legacyCalls, directCalls)
    }

    @Test fun `main and default select first main regardless of enumeration order`() {
        for (requested in listOf(null, "main")) {
            val spy = run(requested, Catalog(listOf(clone, main, main.copy(label = "另一本体"))))
            assertTrue(spy.result.ok)
            assertTrue(spy.legacyCalls.isEmpty())
            assertEquals(listOf(DirectCall("test.app", main, "https://example.test")), spy.directCalls)
            assertNull(spy.result.steps.single().note)
        }
    }

    @Test fun `clone without clone fails before legacy action`() {
        val spy = run("clone", Catalog(listOf(main)))
        assertFalse(spy.result.ok)
        assertEquals("第 1 步（launch）：无法跑分身，可以只跑本体", spy.result.reason)
        assertEquals(Outcome.ACTION_FAILED, spy.result.steps.single().outcome)
        assertEquals(0, spy.result.steps.single().attempts)
        assertTrue(spy.legacyCalls.isEmpty())
        assertTrue(spy.directCalls.isEmpty())
    }

    @Test fun `clone fails without silent fallback when catalog is empty or throws`() {
        val catalogs = listOf(
            Catalog(emptyList()),
            Catalog(error = SecurityException("profiles blocked")),
        )
        for (catalog in catalogs) {
            val spy = run("clone", catalog)
            assertFalse(spy.result.ok)
            assertEquals("第 1 步（launch）：无法跑分身，可以只跑本体", spy.result.reason)
            assertEquals(Outcome.ACTION_FAILED, spy.result.steps.single().outcome)
            assertEquals(0, spy.result.steps.single().attempts)
            assertTrue(spy.legacyCalls.isEmpty())
            assertTrue(spy.directCalls.isEmpty())
        }
    }

    @Test fun `clone selects first clone and calls launchInstance`() {
        val spy = run("clone", Catalog(listOf(main, clone, secondClone)))
        assertTrue(spy.result.ok)
        assertTrue(spy.legacyCalls.isEmpty())
        assertEquals(listOf(DirectCall("test.app", clone, "https://example.test")), spy.directCalls)
    }

    @Test fun `auto prefers main and calls launchInstance`() {
        val spy = run("auto", Catalog(listOf(clone, main)))
        assertTrue(spy.result.ok)
        assertTrue(spy.legacyCalls.isEmpty())
        assertEquals(listOf(DirectCall("test.app", main, "https://example.test")), spy.directCalls)
    }

    @Test fun `auto falls back to first clone and calls launchInstance`() {
        val spy = run("auto", Catalog(listOf(clone, secondClone)))
        assertTrue(spy.result.ok)
        assertTrue(spy.legacyCalls.isEmpty())
        assertEquals(listOf(DirectCall("test.app", clone, "https://example.test")), spy.directCalls)
    }

    @Test fun `missing main does not launch clone`() {
        val spy = run("main", Catalog(listOf(clone)))
        assertFalse(spy.result.ok)
        assertTrue(spy.legacyCalls.isEmpty())
        assertTrue(spy.directCalls.isEmpty())
    }

    @Test fun `absent catalog delegates unchanged to legacy action`() {
        for (requested in listOf(null, "main", "clone", "auto")) {
            for (launched in listOf(true, false)) {
                val spy = run(requested, null, launched = launched)
                assertEquals(launched, spy.result.ok)
                assertEquals(pack(requested).steps.single(), spy.legacyCalls.single())
                assertTrue(spy.directCalls.isEmpty())
            }
        }
    }

    @Test fun `empty or throwing catalog falls back to legacy action for main and auto`() {
        for (catalogFactory in listOf({ Catalog(emptyList()) }, { Catalog(error = IllegalStateException("boom")) })) {
            for (requested in listOf(null, "main", "auto")) {
                for (launched in listOf(true, false)) {
                    val spy = run(requested, catalogFactory(), launched = launched)
                    assertEquals(launched, spy.result.ok)
                    assertEquals(pack(requested).steps.single(), spy.legacyCalls.single())
                    assertTrue(spy.directCalls.isEmpty())
                }
            }
        }
    }

    @Test fun `selected label appears in failure reason and url is preserved`() {
        val spy = run("main", Catalog(listOf(main)), directLaunched = false)
        assertFalse(spy.result.ok)
        assertTrue(spy.result.reason!!.contains(main.label), spy.result.reason)
        assertEquals(listOf(DirectCall("test.app", main, "https://example.test")), spy.directCalls)
        assertTrue(spy.legacyCalls.isEmpty())
        assertNull(spy.result.steps.single().note)
    }

    @Test fun `launchInstance preserves expectation check and trace`() {
        val directCalls = mutableListOf<DirectCall>()
        val base = FakeDevice(Frame("test.app", UiNode(children = listOf(UiNode(text = "首页")))))
        val device = object : Device by base {
            override fun launchInstance(pkg: String, instance: Instance, url: String?): Boolean {
                directCalls += DirectCall(pkg, instance, url)
                return true
            }
        }
        val expectedPack = Packs.parse("""{
            "schemaVersion":1,"id":"instances-expect","requires":["test.app"],"steps":[
                {"do":"launch","app":"test.app","with":{"instance":"clone"},"expect":{"anyText":["首页"]}}
            ]
        }""")
        val result = Runner(device, Builtins.registry, instances = Catalog(listOf(main, clone))).run(expectedPack)
        assertTrue(result.ok)
        assertEquals(listOf(DirectCall("test.app", clone, null)), directCalls)
        assertEquals(1, result.steps.single().attempts)
        assertEquals(Outcome.SUCCESS, result.steps.single().outcome)
    }

    @Test fun `validator accepts auto and retains invalid value checks`() {
        assertEquals(emptyList(), validate(pack("auto")))
        assertTrue(validate(pack("other")).isNotEmpty())
    }

    @Test fun `template is filled before selection`() {
        val legacyCalls = mutableListOf<Step>()
        val directCalls = mutableListOf<DirectCall>()
        val registry = Registry(emptyMap(), emptyMap(), mapOf("launch" to Action(false) { _, step, _ ->
            legacyCalls += step
            true
        }))
        val base = FakeDevice(Frame("test.app", UiNode()))
        val device = object : Device by base {
            override fun launchInstance(pkg: String, instance: Instance, url: String?): Boolean {
                directCalls += DirectCall(pkg, instance, url)
                return true
            }
        }
        val result = Runner(
            device,
            registry,
            initial = mapOf("choice" to kotlinx.serialization.json.JsonPrimitive("auto")),
            instances = Catalog(listOf(clone, main)),
        ).run(pack("{choice}"))
        assertTrue(result.ok)
        assertTrue(legacyCalls.isEmpty())
        assertEquals(listOf(DirectCall("test.app", main, "https://example.test")), directCalls)
    }
}
