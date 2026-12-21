package dev.phoneagent.core

import dev.phoneagent.core.site.Task
import dev.phoneagent.core.site.TaskBadgeState
import dev.phoneagent.core.site.activeTaskIds
import dev.phoneagent.core.site.markTasksRead
import dev.phoneagent.core.site.reconcileActiveTasks
import dev.phoneagent.core.site.resetTaskBadge
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TaskBadgeTest {

    private fun task(id: String, status: String = "active") = Task(
        id = id,
        name = "任务-$id",
        platform = "抖音",
        points = 10,
        status = status,
        linkType = "url",
        linkUrl = "https://example.com/$id",
        deadline = null,
    )

    @Test
    fun `first check records current active tasks as seen without lighting badge`() {
        val state = reconcileActiveTasks(TaskBadgeState(), setOf("t1", "t2"))
        assertTrue(state.initialized)
        assertEquals(setOf("t1", "t2"), state.seenIds)
        assertEquals(emptySet(), state.pendingIds)
        assertEquals(0, state.pendingCount)
    }

    @Test
    fun `first check with empty active list still initializes baseline so later task lights badge`() {
        val baseline = reconcileActiveTasks(TaskBadgeState(), emptySet())
        assertTrue(baseline.initialized)
        assertEquals(0, baseline.pendingCount)

        val next = reconcileActiveTasks(baseline, setOf("t1"))
        assertEquals(setOf("t1"), next.pendingIds)
        assertEquals(1, next.pendingCount)
        assertEquals(emptySet(), next.seenIds)
    }

    @Test
    fun `reconcile lights only for active ids not yet seen`() {
        val baseline = reconcileActiveTasks(TaskBadgeState(), setOf("t1", "t2"))

        val unchanged = reconcileActiveTasks(baseline, setOf("t1", "t2"))
        assertEquals(0, unchanged.pendingCount)

        val published = reconcileActiveTasks(unchanged, setOf("t1", "t2", "t3", "t4"))
        assertEquals(setOf("t1", "t2"), published.seenIds)
        assertEquals(setOf("t3", "t4"), published.pendingIds)
        assertEquals(2, published.pendingCount)
    }

    @Test
    fun `reconcile updates pending when unread tasks expire or more arrive`() {
        val s0 = reconcileActiveTasks(TaskBadgeState(), setOf("t1"))
        val s1 = reconcileActiveTasks(s0, setOf("t1", "t2", "t3"))
        assertEquals(setOf("t2", "t3"), s1.pendingIds)

        // t2 ended before user clicked, t4 was newly published
        val s2 = reconcileActiveTasks(s1, setOf("t1", "t3", "t4"))
        assertEquals(setOf("t1"), s2.seenIds)
        assertEquals(setOf("t3", "t4"), s2.pendingIds)
        assertEquals(2, s2.pendingCount)
    }

    @Test
    fun `markTasksRead moves pending into seen and clears badge`() {
        val s0 = reconcileActiveTasks(TaskBadgeState(), setOf("t1"))
        val s1 = reconcileActiveTasks(s0, setOf("t1", "t2", "t3"))
        assertEquals(2, s1.pendingCount)

        val read = markTasksRead(s1)
        assertTrue(read.initialized)
        assertEquals(setOf("t1", "t2", "t3"), read.seenIds)
        assertEquals(emptySet(), read.pendingIds)
        assertEquals(0, read.pendingCount)

        // Polling the same active set keeps badge hidden
        val afterPoll = reconcileActiveTasks(read, setOf("t1", "t2", "t3"))
        assertEquals(0, afterPoll.pendingCount)

        // Only a newer task triggers the badge again
        val afterNew = reconcileActiveTasks(afterPoll, setOf("t1", "t2", "t3", "t4"))
        assertEquals(setOf("t4"), afterNew.pendingIds)
        assertEquals(1, afterNew.pendingCount)
    }

    @Test
    fun `markTasksRead also absorbs explicitly provided active ids`() {
        val s0 = TaskBadgeState(initialized = true, seenIds = setOf("t1"), pendingIds = setOf("t2"))
        val read = markTasksRead(s0, activeIds = setOf("t2", "t3"))
        assertEquals(setOf("t1", "t2", "t3"), read.seenIds)
        assertEquals(0, read.pendingCount)
    }

    @Test
    fun `activeTaskIds filters only non-blank active tasks`() {
        val ids = activeTaskIds(
            listOf(
                task("t1", "active"),
                task("t2", "completed"),
                task("t3", "paused"),
                task("t4", "active"),
                task("t1", "active"),
                task("   ", "active"),
            ),
        )
        assertEquals(setOf("t1", "t4"), ids)
    }

    @Test
    fun `resetTaskBadge clears baseline so re-login re-establishes seen without alert`() {
        val reset = resetTaskBadge()
        assertFalse(reset.initialized)
        assertEquals(emptySet(), reset.seenIds)
        assertEquals(0, reset.pendingCount)

        val afterLogin = reconcileActiveTasks(reset, setOf("t10", "t11"))
        assertTrue(afterLogin.initialized)
        assertEquals(setOf("t10", "t11"), afterLogin.seenIds)
        assertEquals(0, afterLogin.pendingCount)
    }
}
