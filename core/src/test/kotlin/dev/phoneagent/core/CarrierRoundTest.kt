package dev.phoneagent.core

import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.pack.validate
import dev.phoneagent.core.progress.Progress
import dev.phoneagent.core.progress.ProgressKey
import dev.phoneagent.core.progress.ProgressStore
import dev.phoneagent.core.run.Box
import dev.phoneagent.core.run.CarrierSlot
import dev.phoneagent.core.run.Device
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.Runner
import dev.phoneagent.core.run.Target
import dev.phoneagent.core.run.UiNode
import dev.phoneagent.core.run.carrierInstance
import dev.phoneagent.core.run.carrierLabel
import dev.phoneagent.core.run.carrierRoundSummary
import dev.phoneagent.core.run.carrierSlotLabel
import dev.phoneagent.core.run.parseCarrierSlots
import dev.phoneagent.core.run.runRound
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private class CarrierMemoryProgressStore : ProgressStore {
    private var data: Map<String, String> = emptyMap()
    override fun load(): Map<String, String> = data
    override fun save(all: Map<String, String>) {
        data = all
    }
}

private class CarrierLaunchSpyDevice : Device {
    val launched = mutableListOf<String>()
    private var clock = 0L
    override fun capture() = Frame(launched.lastOrNull(), UiNode(text = "首页"))
    override fun capture(displayId: Int) = capture()
    override fun launch(packageName: String, url: String?): Boolean {
        launched += packageName
        return true
    }
    override fun press(target: Target, long: Boolean) = true
    override fun click(node: UiNode) = true
    override fun type(target: Target, text: String) = true
    override fun setClipboard(text: String) = true
    override fun swipe(from: Box, to: Box, durationMs: Long) = true
    override fun back() = true
    override fun awaitSettle(timeoutMs: Long): Boolean {
        clock += 10
        return true
    }
    override fun nowMs() = clock
}

class CarrierRoundTest {
    @Test
    fun `parseCarrierSlots returns empty list on blank or invalid lines`() {
        assertEquals(emptyList(), parseCarrierSlots(""))
        assertEquals(emptyList(), parseCarrierSlots("   \n\t\r\n  "))
        assertEquals(emptyList(), parseCarrierSlots("invalid-line\n|info.red.virtual|0-小红书\ncontainer||0-小红书"))
    }

    @Test
    fun `parseCarrierSlots parses three standard lines and skips blanks`() {
        val raw = """
            
            container|info.red.virtual|0-小红书
            container|com.xmei.xiyoufs|1-小红书
            
            standalone|dkplugin.mnq.nmk|
        """.trimIndent()

        assertEquals(
            listOf(
                CarrierSlot("container", "info.red.virtual", "0-小红书"),
                CarrierSlot("container", "com.xmei.xiyoufs", "1-小红书"),
                CarrierSlot("standalone", "dkplugin.mnq.nmk", ""),
            ),
            parseCarrierSlots(raw),
        )
    }

    @Test
    fun `parseCarrierSlots supports empty clone with or without trailing pipe and deduplicates`() {
        val raw = "standalone|dkplugin.mnq.nmk|\r\nstandalone|dkplugin.mnq.nmk\r\n  container | info.red.virtual | 0-小红书  "
        assertEquals(
            listOf(
                CarrierSlot("standalone", "dkplugin.mnq.nmk", ""),
                CarrierSlot("container", "info.red.virtual", "0-小红书"),
            ),
            parseCarrierSlots(raw),
        )
    }

    @Test
    fun `carrierLabel maps known packages and preserves unknown packages`() {
        assertEquals("悟空", carrierLabel("info.red.virtual"))
        assertEquals("西游", carrierLabel("com.xmei.xiyoufs"))
        assertEquals("小X独立", carrierLabel("dkplugin.mnq.nmk"))
        assertEquals("com.qihoo.magic", carrierLabel("com.qihoo.magic"))
        assertEquals("悟空#0-小红书", carrierSlotLabel(CarrierSlot("container", "info.red.virtual", "0-小红书")))
        assertEquals("小X独立", carrierSlotLabel(CarrierSlot("standalone", "dkplugin.mnq.nmk", "")))
    }

    @Test
    fun `carrierInstance formats container and standalone instance strings`() {
        assertEquals(
            "container:info.red.virtual#0-小红书",
            carrierInstance(CarrierSlot("container", "info.red.virtual", "0-小红书")),
        )
        assertEquals(
            "container:com.xmei.xiyoufs#1-小红书",
            carrierInstance(CarrierSlot("container", "com.xmei.xiyoufs", "1-小红书")),
        )
        assertEquals(
            "standalone:dkplugin.mnq.nmk",
            carrierInstance(CarrierSlot("standalone", "dkplugin.mnq.nmk", "")),
        )
        assertEquals(
            "standalone:dkplugin.mnq.nmk",
            carrierInstance(CarrierSlot("standalone", "dkplugin.mnq.nmk", "   ")),
        )
    }

    @Test
    fun `carrierRoundSummary continues after single slot failure and formats summary line`() {
        val slots = listOf(
            CarrierSlot("container", "info.red.virtual", "0-小红书"),
            CarrierSlot("container", "info.red.virtual", "1-小红书"),
            CarrierSlot("container", "com.xmei.xiyoufs", "0-小红书"),
            CarrierSlot("standalone", "dkplugin.mnq.nmk", ""),
        )
        val calls = mutableListOf<String>()
        val result = runRound(
            instances = slots.map(::carrierInstance),
            resetBetween = { calls += "reset" },
        ) { inst ->
            calls += "run:$inst"
            if (inst == "container:com.xmei.xiyoufs#0-小红书") "未登录" else null
        }

        assertEquals(
            listOf(
                "run:container:info.red.virtual#0-小红书",
                "reset",
                "run:container:info.red.virtual#1-小红书",
                "reset",
                "run:container:com.xmei.xiyoufs#0-小红书",
                "reset",
                "run:standalone:dkplugin.mnq.nmk",
            ),
            calls,
        )
        assertFalse(result.allOk)
        assertEquals(
            "槽位：悟空#0-小红书 ✅、悟空#1-小红书 ✅、西游#0-小红书 ❌（未登录）、小X独立 ✅",
            carrierRoundSummary(result),
        )
    }

    @Test
    fun `carrier instances isolate progress keys and xhs-carrier-task validates and fills launch template`() {
        val progress = Progress(CarrierMemoryProgressStore())
        val wukong0 = carrierInstance(CarrierSlot("container", "info.red.virtual", "0-小红书"))
        val xiyou0 = carrierInstance(CarrierSlot("container", "com.xmei.xiyoufs", "0-小红书"))
        val standalone = carrierInstance(CarrierSlot("standalone", "dkplugin.mnq.nmk", ""))

        val keyWukong = ProgressKey("小红书", "同名账号", "task-65", wukong0)
        val keyXiyou = ProgressKey("小红书", "同名账号", "task-65", xiyou0)
        val keyStandalone = ProgressKey("小红书", "同名账号", "task-65", standalone)

        progress.mark(keyWukong, "uploaded")
        assertTrue(progress.isDone(keyWukong))
        assertFalse(progress.isDone(keyXiyou))
        assertFalse(progress.isDone(keyStandalone))
        assertEquals("小红书|container:info.red.virtual#0-小红书|同名账号|task-65", keyWukong.serialize())
        assertEquals("小红书|container:com.xmei.xiyoufs#0-小红书|同名账号|task-65", keyXiyou.serialize())
        assertEquals("小红书|standalone:dkplugin.mnq.nmk|同名账号|task-65", keyStandalone.serialize())

        val dir = listOf(File("../packs"), File("packs")).first { it.isDirectory }
        val carrierPack = Packs.parse(File(dir, "xhs-carrier-task.json").readText())
        assertEquals(emptyList(), validate(carrierPack))

        val templateLaunchPack = Packs.parse(
            """{"schemaVersion":1,"id":"carrier-launch-test","requires":["info.red.virtual","dkplugin.mnq.nmk"],"steps":[{"do":"launch","app":"{task.carrierPkg}"}]}""",
        )
        assertEquals(emptyList(), validate(templateLaunchPack))

        val device = CarrierLaunchSpyDevice()
        val okResult = Runner(
            device,
            initial = mapOf("task" to buildJsonObject { put("carrierPkg", "dkplugin.mnq.nmk") }),
        ).run(templateLaunchPack)
        assertTrue(okResult.ok, okResult.reason)
        assertEquals(listOf("dkplugin.mnq.nmk"), device.launched)

        val blockedDevice = CarrierLaunchSpyDevice()
        val blockedResult = Runner(
            blockedDevice,
            initial = mapOf("task" to buildJsonObject { put("carrierPkg", "com.unlisted.app") }),
        ).run(templateLaunchPack)
        assertFalse(blockedResult.ok)
        assertEquals(emptyList(), blockedDevice.launched)
    }
}
