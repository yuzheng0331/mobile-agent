package dev.phoneagent.core

import dev.phoneagent.core.ext.Builtins
import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.pack.validate
import dev.phoneagent.core.run.Box
import dev.phoneagent.core.run.Device
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.INTENT_RESOLVER_PACKAGE
import dev.phoneagent.core.run.Outcome
import dev.phoneagent.core.run.Runner
import dev.phoneagent.core.run.Target
import dev.phoneagent.core.run.UiNode
import dev.phoneagent.core.run.awaitLaunchReady
import kotlin.test.*

private class InstanceDevice(val frame: Frame, val launched: Boolean = true, val pressed: Boolean = true) : Device {
    var screen: ((Long) -> Frame)? = null
    var afterPress: Frame = Frame("test.app", UiNode())
    private var startedAt = nowMs()
    val calls = mutableListOf<String>()
    var hit: Target? = null
    override fun launch(packageName: String, url: String?): Boolean {
        startedAt = nowMs()
        calls += "launch:$packageName:$url"
        return launched
    }
    override fun capture(displayId: Int): Frame { calls += "capture"; return if (hit != null && pressed) afterPress else screen?.invoke(nowMs() - startedAt) ?: frame }
    override fun awaitSettle(timeoutMs: Long): Boolean { calls += "settle"; return true }
    override fun press(target: Target, long: Boolean): Boolean {
        calls += "press:$long"; hit = target; return pressed
    }
    override fun click(node: UiNode): Boolean = error("unexpected click")
    override fun swipe(from: Box, to: Box, durationMs: Long) = error("unexpected swipe")
    override fun type(target: Target, text: String) = error("unexpected type")
    override fun setClipboard(text: String): Boolean = error("unexpected clipboard")
    override fun back() = error("unexpected back")
    override fun nowMs() = System.nanoTime() / 1_000_000
}

class LaunchInstanceTest {
    private val main = UiNode(text = "夸克", bounds = Box(10, 20, 100, 80))
    private val clone = UiNode(text = "Ⅱ·夸克", bounds = Box(110, 20, 200, 80))
    private fun pack(with: String = "") = Packs.parse("""{"schemaVersion":1,"id":"t","requires":["test.app"],"steps":[{"do":"launch","app":"test.app"$with}]}""")
    private fun run(device: InstanceDevice, with: String = ""): Boolean =
        Builtins.registry.actions.getValue("launch").perform(device, pack(with).steps.single(), null)
    private val mainWith = ""","with":{"instance":"main"}"""
    private val cloneWith = ""","with":{"instance":"clone","url":"https://example.test"}"""
    private fun frame(title: Boolean = true, activity: String? = null, option: Boolean = true, mainOption: Boolean = true) = Frame(
        "resolver.app", UiNode(children = listOfNotNull(
            if (mainOption) main else null,
            if (title) UiNode(text = "选择要使用的应用：") else null,
            if (option) clone else null,
        )), activityName = activity,
    )

    @Test fun `clone selects prefixed node after resolver blocked launch`() {
        val device = InstanceDevice(frame(), launched = false)
        assertTrue(run(device, cloneWith))
        assertEquals(clone, device.hit?.node)
        assertEquals(listOf("launch:test.app:https://example.test", "capture", "press:false", "capture"), device.calls)
    }

    @Test fun `generic open with chooser picks the app main option and rejects a missing clone option`() {
        val generic = Frame("com.android.intentresolver", UiNode(children = listOf(
            UiNode(text = "打开方式"), UiNode(text = "小红书"), UiNode(text = "浏览器"),
        )))
        val mainDevice = InstanceDevice(generic, launched = true)
        assertTrue(run(mainDevice, mainWith))
        assertEquals("小红书", mainDevice.hit?.node?.text)
        val cloneDevice = InstanceDevice(generic, launched = true)
        assertFalse(run(cloneDevice, cloneWith))
        assertNull(cloneDevice.hit)
    }

    @Test fun `duplicate label chooser picks the option whose subtree has a numeric clone badge`() {
        val mainNode = UiNode(text = "小红书", bounds = Box(10, 20, 100, 80))
        val cloneNode = UiNode(
            text = "小红书",
            bounds = Box(110, 20, 200, 80),
            children = listOf(UiNode(text = "2", bounds = Box(170, 20, 195, 45))),
        )
        val chooser = Frame("com.hihonor.android.internal.app", UiNode(children = listOf(
            UiNode(text = "使用以下方式打开"), mainNode, cloneNode, UiNode(text = "2", bounds = Box(900, 300, 920, 320)),
        )))
        val wantClone = InstanceDevice(chooser, launched = true)
        assertTrue(run(wantClone, cloneWith))
        assertEquals(cloneNode, wantClone.hit?.node)
        val wantMain = InstanceDevice(chooser, launched = true)
        assertTrue(run(wantMain, mainWith))
        assertEquals(mainNode, wantMain.hit?.node)
    }

    @Test fun `duplicate label chooser picks the option with an extra badge child as clone`() {
        val mainNode = UiNode(text = "小红书", bounds = Box(10, 20, 100, 80))
        val cloneNode = UiNode(
            text = "小红书",
            bounds = Box(110, 20, 200, 80),
            children = listOf(UiNode(desc = "分身角标", bounds = Box(150, 20, 190, 40))),
        )
        val chooser = Frame("com.hihonor.android.internal.app", UiNode(children = listOf(
            UiNode(text = "使用以下方式打开"), mainNode, cloneNode,
        )))
        val wantClone = InstanceDevice(chooser, launched = true)
        assertTrue(run(wantClone, cloneWith))
        assertEquals(cloneNode, wantClone.hit?.node)
        val wantMain = InstanceDevice(chooser, launched = true)
        assertTrue(run(wantMain, mainWith))
        assertEquals(mainNode, wantMain.hit?.node)
    }

    @Test fun `identical duplicate options use reading order - first main second clone`() {
        val a = UiNode(text = "小红书", bounds = Box(10, 20, 100, 80))
        val b = UiNode(text = "小红书", bounds = Box(110, 20, 200, 80))
        val chooser = Frame("com.hihonor.android.internal.app", UiNode(children = listOf(
            UiNode(text = "使用以下方式打开"), a, b,
        )))
        val wantClone = InstanceDevice(chooser, launched = true)
        assertTrue(run(wantClone, cloneWith))
        assertEquals(b, wantClone.hit?.node)
        val wantMain = InstanceDevice(chooser, launched = true)
        assertTrue(run(wantMain, mainWith))
        assertEquals(a, wantMain.hit?.node)
    }

    @Test fun `status bar window nodes are not treated as resolver options`() {
        val statusBar = UiNode(children = listOf(UiNode(text = "22:49", bounds = Box(10, 10, 120, 60))))
        val mainNode = UiNode(text = "小红书", bounds = Box(10, 900, 100, 960))
        val cloneNode = UiNode(
            text = "小红书",
            bounds = Box(110, 900, 200, 960),
            children = listOf(UiNode(text = "2", bounds = Box(170, 900, 195, 925))),
        )
        val dialog = UiNode(children = listOf(
            UiNode(text = "使用以下方式打开"), mainNode, cloneNode,
        ))
        val fixture = Frame("com.hihonor.android.internal.app", UiNode(children = listOf(statusBar, dialog)))
        val wantClone = InstanceDevice(fixture, launched = true)
        assertTrue(run(wantClone, cloneWith))
        assertEquals(cloneNode, wantClone.hit?.node)
        val wantMain = InstanceDevice(fixture, launched = true)
        assertTrue(run(wantMain, mainWith))
        assertEquals(mainNode, wantMain.hit?.node)
    }

    @Test fun `honor style chooser with suffix clone option picks clone and main`() {
        val chooser = Frame("com.hihonor.android.internal.app", UiNode(children = listOf(
            UiNode(text = "打开方式"), UiNode(text = "小红书"), UiNode(text = "小红书分身"),
        )))
        val wantClone = InstanceDevice(chooser, launched = true)
        assertTrue(run(wantClone, cloneWith))
        assertEquals("小红书分身", wantClone.hit?.node?.text)
        val wantMain = InstanceDevice(chooser, launched = true)
        assertTrue(run(wantMain, mainWith))
        assertEquals("小红书", wantMain.hit?.node?.text)
    }

    @Test fun `open with titles select xhs clone`() {
        for (title in listOf("打开方式", "Open with")) {
            val option = UiNode(text = "Ⅱ·小红书", bounds = clone.bounds)
            val device = InstanceDevice(Frame("resolver.app", UiNode(children = listOf(
                UiNode(text = title), UiNode(text = "小红书"), option,
            ))))
            assertTrue(run(device, cloneWith), title)
            assertEquals(option, device.hit?.node)
        }
    }

    @Test fun `resolver appearing after 500 ms is selected`() {
        val device = InstanceDevice(frame()).apply {
            screen = { elapsed -> if (elapsed < 500) Frame("test.app", UiNode()) else frame() }
        }
        val start = device.nowMs()
        assertTrue(run(device, cloneWith))
        assertTrue(device.nowMs() - start >= 500)
        assertEquals(clone, device.hit?.node)
    }

    @Test fun `absent resolver fails after the short poll window`() {
        val device = InstanceDevice(Frame("test.app", UiNode()))
        val start = device.nowMs()
        assertFalse(run(device, cloneWith))
        assertTrue(device.nowMs() - start in 1200..2700)
        assertEquals(1, device.calls.count { it.startsWith("launch:") })
        assertNull(device.hit)
    }

    @Test fun `successful press with resolver still visible fails after confirmation timeout`() {
        val device = InstanceDevice(frame()).apply { afterPress = frame() }
        val start = device.nowMs()
        assertFalse(run(device, cloneWith))
        assertTrue(device.nowMs() - start in 3000..4500)
        assertEquals(1, device.calls.count { it.startsWith("launch:") })
        assertEquals(2, device.calls.count { it == "press:false" })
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
        val plain = Frame("example.app", UiNode(children = listOf(main, clone)))
        val device = InstanceDevice(plain)
        assertFalse(run(device, cloneWith))
        assertNull(device.hit)
    }

    @Test fun `failed press fails action`() {
        assertFalse(run(InstanceDevice(frame(), pressed = false), cloneWith))
    }

    @Test fun `default and main select non-prefixed node when resolver appears`() {
        for (with in listOf("", mainWith)) {
            val device = InstanceDevice(frame(), launched = false)
            assertTrue(run(device, with), with)
            assertEquals(main, device.hit?.node)
            assertEquals(listOf("launch:test.app:null", "capture", "press:false", "capture"), device.calls)
        }
    }

    @Test fun `default and main select non-prefixed option under open with titles and activity`() {
        for (with in listOf("", mainWith)) {
            for (title in listOf("打开方式", "Open with")) {
                val mainXhs = UiNode(text = "小红书", bounds = main.bounds)
                val cloneXhs = UiNode(text = "Ⅱ·小红书", bounds = clone.bounds)
                val device = InstanceDevice(Frame("resolver.app", UiNode(children = listOf(
                    UiNode(text = title), mainXhs, cloneXhs, UiNode(text = "取消"),
                ))), launched = false)
                assertTrue(run(device, with), "$with:$title")
                assertEquals(mainXhs, device.hit?.node)
            }
            val byActivity = InstanceDevice(frame(title = false, activity = "com.android.intentresolver.DoubleAppResolverActivity"), launched = false)
            assertTrue(run(byActivity, with), "$with:activity")
            assertEquals(main, byActivity.hit?.node)
        }
    }

    @Test fun `default and main handle delayed resolver and fail when main option is missing`() {
        for (with in listOf("", mainWith)) {
            val delayed = InstanceDevice(frame(), launched = true).apply {
                screen = { elapsed -> if (elapsed < 500) Frame("test.app", UiNode()) else frame() }
            }
            assertTrue(run(delayed, with), "$with:delayed")
            assertEquals(main, delayed.hit?.node)

            val missingMain = InstanceDevice(frame(mainOption = false), launched = true)
            assertFalse(run(missingMain, with), "$with:missingMain")
            assertNull(missingMain.hit)

            val missingMainByActivity = InstanceDevice(
                frame(title = false, activity = "com.android.intentresolver.DoubleAppResolverActivity", mainOption = false),
                launched = false,
            )
            assertFalse(run(missingMainByActivity, with), "$with:missingMainByActivity")
            assertNull(missingMainByActivity.hit)
        }
    }

    @Test fun `main selects non-prefixed node when resolver appears after 1200 ms`() {
        val device = InstanceDevice(frame(), launched = false).apply {
            screen = { elapsed -> if (elapsed < 600) Frame("test.app", UiNode()) else frame() }
        }
        val start = device.nowMs()
        assertTrue(run(device, mainWith))
        assertTrue(device.nowMs() - start >= 600)
        assertEquals(main, device.hit?.node)
    }

    @Test fun `default and main without resolver click nothing and preserve launch result`() {
        for (with in listOf("", mainWith)) for (result in listOf(true, false)) {
            val device = InstanceDevice(Frame("test.app", UiNode()), launched = result)
            assertEquals(result, run(device, with), "$with:$result")
            assertNull(device.hit)
            assertEquals(1, device.calls.count { it.startsWith("launch:") })
            assertEquals("launch:test.app:null", device.calls.first())
            assertTrue(device.calls.none { it.startsWith("press:") })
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

    @Test fun `task inst is in let and instance validation scope`() {
        val pack = Packs.parse("""{"schemaVersion":1,"id":"t","requires":["test.app"],"steps":[
            {"let":{"inst":"task.inst"}},
            {"do":"launch","app":"test.app","with":{"instance":"{task.inst}"}}
        ]}""")
        assertEquals(emptyList(), validate(pack))
    }

    private fun templatePack(value: String) = Packs.parse("""{"schemaVersion":1,"id":"t","requires":["test.app"],"steps":[
        {"let":{"inst":"$value"}},
        {"do":"launch","app":"test.app","with":{"instance":"{inst}","url":"https://example.test"}}
    ]}""")

    @Test fun `template clone selects clone after launch is blocked`() {
        val device = InstanceDevice(frame(), launched = false)
        val pack = templatePack("'clone'")
        assertEquals(emptyList(), validate(pack))
        assertTrue(Runner(device).run(pack).ok)
        assertEquals(clone, device.hit?.node)
        assertEquals(listOf("launch:test.app:https://example.test", "capture", "press:false", "capture"), device.calls)
    }

    @Test fun `template main selects main on resolver and preserves launch result without resolver`() {
        val pack = templatePack("'main'")
        assertEquals(emptyList(), validate(pack))
        val onResolver = InstanceDevice(frame(), launched = false)
        assertTrue(Runner(onResolver).run(pack).ok)
        assertEquals(main, onResolver.hit?.node)
        assertEquals(listOf("launch:test.app:https://example.test", "capture", "press:false", "capture"), onResolver.calls)

        for (launched in listOf(true, false)) {
            val device = InstanceDevice(Frame("test.app", UiNode()), launched = launched)
            assertEquals(launched, Runner(device).run(pack).ok)
            assertEquals("launch:test.app:https://example.test", device.calls.first())
            assertNull(device.hit)
        }
    }

    @Test fun `invalid filled instance fails with actual value and never launches`() {
        for (value in listOf("'other'", "''", "42", "true")) {
            val pack = templatePack(value)
            assertEquals(emptyList(), validate(pack))
            val device = InstanceDevice(frame())
            val result = Runner(device).run(pack)
            assertFalse(result.ok)
            assertEquals(Outcome.ACTION_FAILED, result.steps.single().outcome)
            assertTrue(result.reason!!.contains("实际值："), result.reason)
            assertTrue(result.reason!!.contains(value.replace("'", "")), result.reason)
            assertEquals(emptyList(), device.calls)
        }
    }

    @Test fun `literal clone still works through runner`() {
        val device = InstanceDevice(frame(), launched = false)
        assertTrue(Runner(device).run(pack(cloneWith)).ok)
        assertEquals(clone, device.hit?.node)
        assertEquals(listOf("launch:test.app:https://example.test", "capture", "press:false", "capture"), device.calls)
    }

    @Test fun `validator accepts task path and mixed instance templates`() {
        for (value in listOf("{task.instance}", "prefix-{task.instance}")) {
            assertEquals(emptyList(), validate(pack(""","with":{"instance":"$value"}""")))
        }
    }

    @Test fun `validator checks instance template variables and syntax`() {
        for (value in listOf("{missing}", "{task.missing}", "{}", "{inst", "inst}", "{ }")) {
            assertTrue(validate(pack(""","with":{"instance":"$value"}""")).isNotEmpty(), value)
        }
    }

    @Test fun `awaitLaunchReady returns immediately when intent resolver is in front`() {
        var now = 0L
        val immediateSleeps = mutableListOf<Long>()
        assertTrue(
            awaitLaunchReady(
                packageName = "com.xingin.xhs",
                foreground = { INTENT_RESOLVER_PACKAGE },
                nowMs = { now },
                sleep = { ms -> immediateSleeps += ms; now += ms },
            ),
        )
        assertEquals(0L, now)
        assertEquals(emptyList(), immediateSleeps)

        var delayedNow = 0L
        val delayedSleeps = mutableListOf<Long>()
        assertTrue(
            awaitLaunchReady(
                packageName = "com.xingin.xhs",
                foreground = { if (delayedNow >= 150L) INTENT_RESOLVER_PACKAGE else "dev.phoneagent.app" },
                nowMs = { delayedNow },
                sleep = { ms -> delayedSleeps += ms; delayedNow += ms },
            ),
        )
        assertEquals(150L, delayedNow)
        assertEquals(listOf(150L), delayedSleeps)
    }

    @Test fun `awaitLaunchReady preserves normal launch and full timeout without resolver`() {
        var directNow = 0L
        val directSleeps = mutableListOf<Long>()
        assertTrue(
            awaitLaunchReady(
                packageName = "com.xingin.xhs",
                foreground = { if (directNow >= 300L) "com.xingin.xhs" else "dev.phoneagent.app" },
                nowMs = { directNow },
                sleep = { ms -> directSleeps += ms; directNow += ms },
            ),
        )
        assertEquals(300L, directNow)
        assertEquals(listOf(150L, 150L), directSleeps)

        var timeoutNow = 0L
        val timeoutSleeps = mutableListOf<Long>()
        assertFalse(
            awaitLaunchReady(
                packageName = "com.xingin.xhs",
                foreground = { "dev.phoneagent.app" },
                nowMs = { timeoutNow },
                sleep = { ms -> timeoutSleeps += ms; timeoutNow += ms },
            ),
        )
        assertEquals(1_500L, timeoutNow)
        assertEquals(List(10) { 150L }, timeoutSleeps)
    }

    @Test fun `retries only resolver handling when option is initially missing without relaunching`() {
        val device = InstanceDevice(frame(option = false), launched = true).apply {
            screen = {
                val captures = calls.count { it == "capture" }
                if (captures >= 2) frame(option = true) else frame(option = false)
            }
        }
        assertTrue(run(device, cloneWith))
        assertEquals(1, device.calls.count { it.startsWith("launch:") })
        assertEquals(1, device.calls.count { it == "press:false" })
        assertEquals(clone, device.hit?.node)
    }

    @Test fun `fails after single launch when resolver is absent or option stays missing`() {
        val absent = InstanceDevice(Frame("test.app", UiNode()), launched = false)
        assertFalse(run(absent, cloneWith))
        assertEquals(1, absent.calls.count { it.startsWith("launch:") })
        assertNull(absent.hit)

        val missingOption = InstanceDevice(frame(option = false), launched = true)
        assertFalse(run(missingOption, cloneWith))
        assertEquals(1, missingOption.calls.count { it.startsWith("launch:") })
        assertEquals(2, missingOption.calls.count { it == "capture" })
        assertNull(missingOption.hit)
    }

    @Test fun `does not relaunch or retry resolver when first attempt succeeds`() {
        val device = InstanceDevice(frame(), launched = true)
        assertTrue(run(device, cloneWith))
        assertEquals(1, device.calls.count { it.startsWith("launch:") })
        assertEquals(1, device.calls.count { it == "press:false" })
        assertEquals(clone, device.hit?.node)
    }
}
