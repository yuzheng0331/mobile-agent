package dev.phoneagent.core

import dev.phoneagent.core.ext.Builtins
import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.pack.validate
import dev.phoneagent.core.run.Box
import dev.phoneagent.core.run.Device
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.Target
import dev.phoneagent.core.run.UiNode
import kotlin.test.*

private class InstanceDevice(val frame: Frame, val launched: Boolean = true, val pressed: Boolean = true) : Device {
    val calls = mutableListOf<String>()
    var hit: Target? = null
    override fun launch(packageName: String, url: String?): Boolean {
        calls += "launch:$packageName:$url"
        return launched
    }
    override fun capture(displayId: Int): Frame { calls += "capture"; return frame }
    override fun awaitSettle(timeoutMs: Long): Boolean { calls += "settle"; return true }
    override fun press(target: Target, long: Boolean): Boolean {
        calls += "press:$long"; hit = target; return pressed
    }
    override fun swipe(from: Box, to: Box, durationMs: Long) = error("unexpected swipe")
    override fun type(target: Target, text: String) = error("unexpected type")
    override fun setClipboard(text: String): Boolean = error("unexpected clipboard")
    override fun back() = error("unexpected back")
    override fun nowMs() = 0L
}

class LaunchInstanceTest {
    private val clone = UiNode(text = "Ⅱ·夸克", bounds = Box(10, 20, 100, 80))
    private fun pack(with: String = "") = Packs.parse("""{"schemaVersion":1,"id":"t","requires":["test.app"],"steps":[{"do":"launch","app":"test.app"$with}]}""")
    private fun run(device: InstanceDevice, with: String = ""): Boolean =
        Builtins.registry.actions.getValue("launch").perform(device, pack(with).steps.single(), null)
    private val cloneWith = ""","with":{"instance":"clone","url":"https://example.test"}"""
    private fun frame(title: Boolean = true, activity: String? = null, option: Boolean = true) = Frame(
        "resolver.app", UiNode(children = listOfNotNull(
            UiNode(text = "夸克"),
            if (title) UiNode(text = "选择要使用的应用：") else null,
            if (option) clone else null,
        )), activityName = activity,
    )

    @Test fun `clone selects prefixed node after resolver blocked launch`() {
        val device = InstanceDevice(frame(), launched = false)
        assertTrue(run(device, cloneWith))
        assertEquals(clone, device.hit?.node)
        assertEquals(listOf("launch:test.app:https://example.test", "settle", "capture", "press:false"), device.calls)
    }

    @Test fun `activity identifies resolver without title`() {
        val device = InstanceDevice(frame(title = false, activity = "example.DoubleAppResolverActivity"))
        assertTrue(run(device, cloneWith))
        assertEquals(clone, device.hit?.node)
    }

    @Test fun `missing clone fails without clicking main`() {
        val device = InstanceDevice(frame(option = false))
        assertFalse(run(device, cloneWith))
        assertNull(device.hit)
    }

    @Test fun `unrecognized screen fails even with prefixed text`() {
        val device = InstanceDevice(frame(title = false))
        assertFalse(run(device, cloneWith))
        assertNull(device.hit)
    }

    @Test fun `failed press fails action`() {
        assertFalse(run(InstanceDevice(frame(), pressed = false), cloneWith))
    }

    @Test fun `default and main only call launch and preserve result`() {
        for (with in listOf("", ""","with":{"instance":"main"}""")) for (result in listOf(true, false)) {
            val device = InstanceDevice(frame(), launched = result)
            assertEquals(result, run(device, with))
            assertEquals(listOf("launch:test.app:null"), device.calls)
        }
    }

    @Test fun `validator rejects invalid instance values`() {
        for (value in listOf("\"other\"", "\"\"", "null", "1", "true", "[]", "{}")) {
            assertTrue(validate(pack(""","with":{"instance":$value}""")).any { "instance" in it }, value)
        }
    }

    @Test fun `validator accepts main clone and default`() {
        for (with in listOf("", ""","with":{"instance":"main"}""", cloneWith)) assertEquals(emptyList(), validate(pack(with)))
    }

    @Test fun `task instance is in validation scope`() {
        val pack = Packs.parse("""{"schemaVersion":1,"id":"t","requires":[],"steps":[{"let":{"label":"task.instance"}}]}""")
        assertEquals(emptyList(), validate(pack))
    }
}
