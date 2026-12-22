package dev.phoneagent.core

import dev.phoneagent.core.run.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ProgressCardsTest {
    @Test
    fun `unmatched submissions annotate blocked tasks including offline and mixed progress`() {
        val tasks = listOf(ProgressTaskInfo(" TaSk ", "警告任务", "小红书"), ProgressTaskInfo("normal", "正常", "抖音"))
        val snapshot = mapOf("小红书|main|账号|TaSk" to "uploaded")
        val blocks = progressCardBlocks(tasks, snapshot, emptyList(), unmatchedSubmissions = mapOf("TASK" to 2, " task " to 1))
            .associateBy { it.taskId }
        assertEquals(3, blocks.getValue("TaSk").unmatchedSubmissions)
        assertEquals(1, blocks.getValue("TaSk").doneCount)
        assertEquals(0, blocks.getValue("normal").unmatchedSubmissions)
        assertEquals(0, progressCardBlocks(tasks, snapshot, emptyList()).first().unmatchedSubmissions)
        val offline = progressCardBlocks(emptyList(), emptyMap(), emptyList(), unmatchedSubmissions = mapOf("OLD" to 2)).single()
        assertEquals("old", offline.taskId)
        assertEquals(2, offline.unmatchedSubmissions)
    }

    private val slots = listOf(CarrierSlot("standalone", "dkplugin.mnq.nmk"))
    private val snapshot = linkedMapOf(
        "抖音|main|同名|dy-old" to "uploaded",
        "小红书|main|同名|xhs-old" to "uploaded",
        "小红书|clone|分身号|xhs-old" to "uploaded",
        "微信|main|微信号|wx-old" to "uploaded",
        "小红书|standalone:dkplugin.mnq.nmk|slot|xhs-old" to "uploaded",
    )

    @Test
    fun `cards isolate platform accounts completion and carrier slots`() {
        val blocks = progressCardBlocks(listOf(
            ProgressTaskInfo("dy-new", "抖音新任务", "抖音"),
            ProgressTaskInfo("xhs-new", "小红书新任务", "小红书"),
        ), snapshot, slots).associateBy { it.taskId }
        val dy = blocks.getValue("dy-new")
        assertEquals(listOf("同名"), dy.mainRows.map { it.account })
        assertEquals(0, dy.doneCount)
        assertEquals(1, dy.totalCount)
        assertTrue(dy.slotRows.isEmpty())
        assertEquals(3, blocks.getValue("xhs-new").totalCount)
        assertEquals(0, blocks.getValue("xhs-new").doneCount)
        assertEquals(3, blocks.getValue("xhs-old").doneCount)
        assertEquals("微信", blocks.getValue("wx-old").platform)
        assertEquals(1, blocks.getValue("wx-old").totalCount)
    }

    @Test
    fun `cached metadata survives serialization updates empty fetch and offline projection`() {
        val original = listOf(ProgressTaskInfo("dy-old", "历史任务", "抖音"))
        val persisted = Json.encodeToString(original)
        val loaded = Json.decodeFromString<List<ProgressTaskInfo>>(persisted)
        assertEquals(original, mergeProgressTaskInfo(loaded, emptyList()))
        assertEquals(original, mergeProgressTaskInfo(loaded, listOf(ProgressTaskInfo("dy-old", "", ""))))
        val blocks = progressCardBlocks(emptyList(), snapshot, slots, loaded).associateBy { it.taskId }
        assertEquals("历史任务", blocks.getValue("dy-old").title)
        assertEquals("抖音", blocks.getValue("dy-old").platform)
        assertEquals("xhs-old", blocks.getValue("xhs-old").title)
        val fresh = progressCardBlocks(listOf(ProgressTaskInfo("dy-old", "新名称", "抖音")), snapshot, slots, loaded)
        assertEquals("新名称", fresh.first().title)
        assertTrue(progressCardBlocks(emptyList(), emptyMap(), slots, loaded).isEmpty())
    }

    @Test
    fun `legacy and failed keys infer platform without counting failures as completed`() {
        val blocks = progressCardBlocks(listOf(ProgressTaskInfo("pending", "待完成", "抖音")), mapOf(
            "抖音|旧账号|legacy-id" to "uploaded",
            "抖音|main|失败号|failed-id" to "failed",
            "bad-key" to "uploaded",
        ), slots, listOf(ProgressTaskInfo("legacy-id", "缓存名", "")))
        assertEquals(listOf("pending", "legacy-id"), blocks.map { it.taskId })
        assertEquals("抖音", blocks.last().platform)
        assertEquals("缓存名", blocks.last().title)
        assertEquals(0, blocks.first().doneCount)
        assertEquals(listOf("旧账号"), blocks.first().mainRows.map { it.account })
    }

    @Test
    fun `site user id account rows are hidden from cards`() {
        val snapshot = mapOf(
            "小红书|main|7440be73-220e-4553-8249-e0104017adba|task-a" to "uploaded",
            "小红书|main|凤栖\n小红书号 42047785410|task-a" to "uploaded",
            "抖音|main|7440be73-220e-4553-8249-e0104017adba|task-b" to "uploaded",
            "抖音|main|ypc13|task-b" to "uploaded",
        )
        val blocks = progressCardBlocks(
            listOf(ProgressTaskInfo("task-a", "小红书任务", "小红书"), ProgressTaskInfo("task-b", "抖音任务", "抖音")),
            snapshot, emptyList(),
        )
        val xhs = blocks.first { it.taskId == "task-a" }
        assertEquals(listOf("凤栖\n小红书号 42047785410"), xhs.mainRows.map { it.account })
        assertEquals(1, xhs.totalCount)
        assertEquals(1, xhs.doneCount)
        val dy = blocks.first { it.taskId == "task-b" }
        assertEquals(listOf("ypc13"), dy.mainRows.map { it.account })
        assertEquals(1, dy.totalCount)
        assertEquals(1, dy.doneCount)
    }

    @Test
    fun `account labels use platform vocabulary`() {
        val main = ProgressRow("main", "账号", true)
        val clone = main.copy(instance = "clone")
        assertEquals("账号", progressAccountLabel("抖音", main))
        assertEquals("账号", progressAccountLabel("抖音", clone))
        assertEquals("账号", progressAccountLabel("微信", main))
        assertEquals("本体·账号", progressAccountLabel("小红书", main))
        assertEquals("系统分身·账号", progressAccountLabel("小红书", clone))
    }

    @Test
    fun `site platform overrides conflicting progress and ambiguous offline data stays isolated`() {
        val conflicting = mapOf(
            "抖音|main|抖音号|shared-id" to "uploaded",
            "小红书|main|红书号|shared-id" to "uploaded",
        )
        val online = progressCardBlocks(listOf(ProgressTaskInfo("shared-id", "名称", "抖音")), conflicting, slots).single()
        assertEquals(listOf("抖音号"), online.mainRows.map { it.account })
        assertEquals(1, online.doneCount)
        val offline = progressCardBlocks(emptyList(), conflicting, slots).single()
        assertTrue(offline.mainRows.isEmpty() && offline.slotRows.isEmpty())
    }
}
