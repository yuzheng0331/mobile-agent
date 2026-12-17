package dev.phoneagent.core

import dev.phoneagent.core.run.CarrierSlot
import dev.phoneagent.core.run.ProgressRow
import dev.phoneagent.core.run.progressMatrix
import dev.phoneagent.core.run.uploadedProgressEntries
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ProgressMatrixTest {
    private val sampleSlots = listOf(
        CarrierSlot("container", "info.red.virtual", "0-小红书"),
        CarrierSlot("container", "info.red.virtual", "1-小红书"),
        CarrierSlot("container", "com.xmei.xiyoufs", "0-小红书"),
        CarrierSlot("standalone", "dkplugin.mnq.nmk", ""),
    )

    @Test
    fun `all completed renders full ratio with main before clone and slots after`() {
        val tasks = listOf("task-longhu-001" to "⑦龙湖石家庄.150关注,180点赞")
        val entries = listOf(
            Triple("task-longhu-001", "clone", "155.01"),
            Triple("task-longhu-001", "main", "凤栖"),
            Triple("task-longhu-001", "main", "凤"),
            Triple("task-longhu-001", "container:info.red.virtual#0-小红书", "slot"),
            Triple("task-longhu-001", "container:info.red.virtual#1-小红书", "slot"),
            Triple("task-longhu-001", "container:com.xmei.xiyoufs#0-小红书", "slot"),
            Triple("task-longhu-001", "standalone:dkplugin.mnq.nmk", "slot"),
        )

        val actual = progressMatrix(tasks, entries, sampleSlots)

        val expected = """
            ⑦龙湖石家庄.150关注,180点赞  7/7
              本体/分身  main·凤 ✅   main·凤栖 ✅   clone·155.01 ✅
              承载槽位   悟空#0-小红书 ✅   悟空#1-小红书 ✅   西游#0-小红书 ✅   小X独立 ✅
        """.trimIndent()
        assertEquals(expected, actual)
        assertFalse("⬜" in actual)
        assertTrue(actual.indexOf("本体/分身") < actual.indexOf("承载槽位"))
        assertTrue(actual.indexOf("main·凤") < actual.indexOf("clone·155.01"))
    }

    @Test
    fun `missing accounts and slots render unchecked and preserve site task order`() {
        val tasks = listOf(
            "task-newest" to "⑦龙湖石家庄.150关注,180点赞",
            "task-older" to "⑥杭州.100关注",
        )
        val entries = listOf(
            // task-older 全完成，建立全部已知 main/clone 号位
            Triple("task-older", "main", "凤"),
            Triple("task-older", "main", "凤栖"),
            Triple("task-older", "clone", "155.01"),
            Triple("task-older", "clone", "155.02"),
            Triple("task-older", "clone", "155.03"),
            Triple("task-older", "container:info.red.virtual#0-小红书", "slot"),
            Triple("task-older", "container:info.red.virtual#1-小红书", "slot"),
            Triple("task-older", "container:com.xmei.xiyoufs#0-小红书", "slot"),
            Triple("task-older", "standalone:dkplugin.mnq.nmk", "slot"),
            // task-newest 缺 clone·155.02 和 西游#0-小红书
            Triple("task-newest", "main", "凤"),
            Triple("task-newest", "main", "凤栖"),
            Triple("task-newest", "clone", "155.01"),
            Triple("task-newest", "clone", "155.03"),
            Triple("task-newest", "container:info.red.virtual#0-小红书", "slot"),
            Triple("task-newest", "container:info.red.virtual#1-小红书", "slot"),
            Triple("task-newest", "standalone:dkplugin.mnq.nmk", "slot"),
        )

        val actual = progressMatrix(tasks, entries, sampleSlots)

        val expected = """
            ⑦龙湖石家庄.150关注,180点赞  7/9
              本体/分身  main·凤 ✅   main·凤栖 ✅   clone·155.01 ✅   clone·155.02 ⬜   clone·155.03 ✅
              承载槽位   悟空#0-小红书 ✅   悟空#1-小红书 ✅   西游#0-小红书 ⬜   小X独立 ✅

            ⑥杭州.100关注  9/9
              本体/分身  main·凤 ✅   main·凤栖 ✅   clone·155.01 ✅   clone·155.02 ✅   clone·155.03 ✅
              承载槽位   悟空#0-小红书 ✅   悟空#1-小红书 ✅   西游#0-小红书 ✅   小X独立 ✅
        """.trimIndent()
        assertEquals(expected, actual)
    }

    @Test
    fun `missing or blank site task name falls back to first 8 chars of task id`() {
        val tasks = listOf(
            "1122334455667788" to "   ",
            "known-task-id" to "⑤南京.80点赞",
        )
        val entries = listOf(
            Triple("known-task-id", "main", "凤"),
            Triple("946b5715-dead-beef-0001", "main", "凤"),
        )

        val actual = progressMatrix(tasks, entries, emptyList())

        val expected = """
            11223344  0/1
              本体/分身  main·凤 ⬜

            ⑤南京.80点赞  1/1
              本体/分身  main·凤 ✅

            946b5715  1/1
              本体/分身  main·凤 ✅
        """.trimIndent()
        assertEquals(expected, actual)
    }

    @Test
    fun `empty carrier slots omits slot line and counts only main and clone`() {
        val tasks = listOf("task-1" to "④苏州.50关注")
        val entries = listOf(
            Triple("task-1", "main", "凤"),
            Triple("task-1", "clone", "155.01"),
        )

        val actual = progressMatrix(tasks, entries, emptyList())

        val expected = """
            ④苏州.50关注  2/2
              本体/分身  main·凤 ✅   clone·155.01 ✅
        """.trimIndent()
        assertEquals(expected, actual)
        assertFalse("承载槽位" in actual)
    }

    @Test
    fun `empty progress handles both empty tasks and pending site tasks`() {
        assertEquals("暂无进度", progressMatrix(emptyList(), emptyList(), sampleSlots))
        assertEquals("暂无进度", progressMatrix(emptyList(), emptyList(), emptyList()))

        val withSlots = progressMatrix(
            tasks = listOf("task-new" to "⑧北京.200关注"),
            entries = emptyList(),
            slots = listOf(
                CarrierSlot("container", "info.red.virtual", "0-小红书"),
                CarrierSlot("standalone", "dkplugin.mnq.nmk", ""),
            ),
        )
        assertEquals(
            """
                ⑧北京.200关注  0/2
                  承载槽位   悟空#0-小红书 ⬜   小X独立 ⬜
            """.trimIndent(),
            withSlots,
        )

        val withoutSlots = progressMatrix(
            tasks = listOf("task-new" to "⑧北京.200关注"),
            entries = emptyList(),
            slots = emptyList(),
        )
        assertEquals("⑧北京.200关注  0/0", withoutSlots)
    }

    @Test
    fun `uploadedProgressEntries filters uploaded only and normalizes legacy keys`() {
        val snapshot = linkedMapOf(
            "小红书|凤|task-1" to "uploaded",
            "小红书|main|凤栖|task-1" to "failed",
            "小红书|clone|155.01|task-1" to "uploaded",
            "小红书|container:info.red.virtual#0-小红书|slot|task-1" to "uploaded",
            "bad-key" to "uploaded",
        )

        val entries = uploadedProgressEntries(snapshot)

        assertEquals(
            listOf(
                Triple("task-1", "main", "凤"),
                Triple("task-1", "clone", "155.01"),
                Triple("task-1", "container:info.red.virtual#0-小红书", "slot"),
            ),
            entries,
        )
        // 验证 ProgressRow 数据类字段
        val row = ProgressRow(instance = "main", account = "凤", done = true)
        assertEquals("main", row.instance)
        assertEquals("凤", row.account)
        assertTrue(row.done)
    }
}
