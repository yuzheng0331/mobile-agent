package dev.phoneagent.core

import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.pack.Step
import dev.phoneagent.core.pack.validate
import dev.phoneagent.core.run.DouyinTaskOutcome
import dev.phoneagent.core.run.DouyinTaskStatus
import dev.phoneagent.core.run.douyinBatchSummary
import dev.phoneagent.core.run.hasDouyinAction
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DouyinTaskTest {
    private fun packsDir(): File = listOf(File("../packs"), File("packs")).first { it.isDirectory }

    private fun allSteps(steps: List<Step>): List<Step> =
        steps.flatMap { listOf(it) + allSteps(it.then.orEmpty()) + allSteps(it.body.orEmpty()) }

    @Test
    fun `merged douyin-task pack parses, validates, and branches on task actions`() {
        val raw = File(packsDir(), "douyin-task.json").readText()
        val pack = Packs.parse(raw)
        assertEquals("douyin-task", pack.id)
        assertEquals(emptyList(), validate(pack), "douyin-task.json should validate cleanly")
        assertTrue("com.ss.android.ugc.aweme" in pack.requires)
        assertTrue("com.larus.nova" in pack.requires)

        val flat = allSteps(pack.steps)
        val conds = flat.mapNotNull { it.cond }.toSet()
        assertTrue("task.actions.comment" in conds)
        assertTrue("!task.actions.comment" in conds)
        assertTrue("task.actions.follow" in conds)
        assertTrue("task.actions.like" in conds)
        assertTrue("task.actions.favorite" in conds)

        assertTrue("union(accountsTop, accountsBottom)" in raw)
        assertTrue("task.commentsPerAccount" in raw)
        assertTrue("humanize(within(lines(raw), 2, 80), 7)" in raw)
        assertTrue("{task.description}" in raw)
        assertTrue("根据下面这条抖音口令写" in raw)
        assertTrue("已关注" in raw)
        assertTrue("已点赞" in raw)
        assertTrue("已收藏" in raw)

        val prompt = flat.first {
            it.action == "type" && it.with["text"]?.jsonPrimitive?.content?.contains("{task.description}") == true
        }.with.getValue("text").jsonPrimitive.content
        assertTrue("根据下面这条抖音口令写" in prompt.lineSequence().first())
    }

    @Test
    fun `hasDouyinAction checks follow like favorite and comment keywords`() {
        assertTrue(hasDouyinAction("(铭)30评论④限1号1评"))
        assertTrue(hasDouyinAction("①洛阳偃师万.200关注,点赞评论各400"))
        assertTrue(hasDouyinAction("收藏100"))
        assertTrue(hasDouyinAction("只点一个赞"))
        assertTrue(hasDouyinAction("关一下"))
        assertFalse(hasDouyinAction("纯浏览任务"))
        assertFalse(hasDouyinAction("转发200"))
        assertFalse(hasDouyinAction(""))
    }

    @Test
    fun `douyinBatchSummary formats done skipped and failed tasks`() {
        val text = douyinBatchSummary(
            listOf(
                DouyinTaskOutcome("(铭)30评论④限1号1评", DouyinTaskStatus.DONE),
                DouyinTaskOutcome("①洛阳偃师万.200关注,点赞评论各400", DouyinTaskStatus.FAILED, "第 7 步（打开评论面板）"),
                DouyinTaskOutcome("纯浏览任务", DouyinTaskStatus.SKIPPED, "没有互动要求"),
            ),
        )
        val lines = text.lines()
        assertEquals("抖音任务：3 条", lines[0])
        assertEquals("  (铭)30评论④限1号1评  ✅ 完成", lines[1])
        assertTrue(lines[2].startsWith("  ①洛阳偃师万"))
        assertTrue("…" in lines[2])
        assertTrue(lines[2].endsWith("❌ 第 7 步（打开评论面板）"))
        assertEquals("  纯浏览任务  ⏭ 跳过（没有互动要求）", lines[3])
    }
}
