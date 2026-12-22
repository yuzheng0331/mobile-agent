package dev.phoneagent.core

import dev.phoneagent.core.progress.Progress
import dev.phoneagent.core.progress.ProgressKey
import dev.phoneagent.core.progress.ProgressStore
import dev.phoneagent.core.run.roundPlan
import dev.phoneagent.core.run.roundSummary
import dev.phoneagent.core.run.runRound
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private class InMemoryProgressStore(
    initial: Map<String, String> = emptyMap(),
) : ProgressStore {
    private var data: Map<String, String> = initial
    override fun load(): Map<String, String> = data
    override fun save(all: Map<String, String>) {
        data = all
    }
}

class RoundTest {
    @Test fun `unsupported clone is reported as skipped without failing the round`() {
        val reason = dev.phoneagent.core.run.CLONE_SKIPPED + "unsupported"
        val result = runRound(listOf("main", "clone")) { if (it == "clone") reason else null }
        assertTrue(result.allOk)
        assertTrue(result.failures.isEmpty())
        assertEquals(reason, result.skipped.single().error)
        assertFalse(result.skipped.single().ok)
    }
    @Test
    fun `roundPlan returns main only when clone excluded and main before clone when included`() {
        assertEquals(listOf("main"), roundPlan(false))
        assertEquals(listOf("main", "clone"), roundPlan(true))
    }

    @Test
    fun `roundSummary counts uploaded main and clone accounts for target platform and task`() {
        val progress = Progress(InMemoryProgressStore())
        progress.mark(ProgressKey("小红书", "凤栖", "task-1", "main"), "uploaded")
        progress.mark(ProgressKey("小红书", "凤", "task-1", "main"), "uploaded")
        progress.mark(ProgressKey("小红书", "苍梧", "task-1", "main"), "uploaded")
        // Non-uploaded / other-task / other-platform entries must not be counted.
        progress.mark(ProgressKey("小红书", "分身一", "task-1", "clone"), "failed")
        progress.mark(ProgressKey("小红书", "分身二", "task-2", "clone"), "uploaded")
        progress.mark(ProgressKey("抖音", "ypc18", "task-1", "main"), "uploaded")

        val summary = roundSummary(progress, taskId = "task-1", platform = "小红书")
        assertTrue("本体 3" in summary, "expected 本体 3 in: $summary")
        assertTrue("分身 0" in summary, "expected 分身 0 in: $summary")
        assertEquals("本轮：本体 3 个号完成，分身 0 个号完成", summary)
    }

    @Test
    fun `roundSummary counts both instances and normalizes legacy 3-segment keys to main`() {
        val store = InMemoryProgressStore(
            mapOf(
                "小红书|旧号|task-9" to "uploaded",
                "小红书|main|新号|task-9" to "uploaded",
                "小红书|clone|分身一|task-9" to "uploaded",
                "小红书|clone|分身二|task-9" to "uploaded",
                "小红书|clone|分身三|task-9" to "failed",
            ),
        )
        val summary = roundSummary(Progress(store), taskId = "task-9", platform = "小红书")
        assertEquals("本轮：本体 2 个号完成，分身 2 个号完成", summary)
    }

    @Test
    fun `single instance failure does not abort remaining instances and resets between them`() {
        val calls = mutableListOf<String>()
        val result = runRound(
            instances = roundPlan(true),
            resetBetween = { calls += "reset" },
        ) { inst ->
            calls += "run:$inst"
            if (inst == "main") "小红书没打开到首页" else null
        }

        assertEquals(listOf("run:main", "reset", "run:clone"), calls)
        assertFalse(result.allOk)
        assertEquals(1, result.failures.size)
        assertEquals("main", result.failures.single().instance)
        assertEquals("小红书没打开到首页", result.failures.single().error)
        assertEquals(listOf(false, true), result.outcomes.map { it.ok })
    }

    @Test
    fun `thrown exception in first instance is captured and remaining instances still execute`() {
        val calls = mutableListOf<String>()
        val result = runRound(
            instances = roundPlan(true),
            resetBetween = { calls += "reset" },
        ) { inst ->
            calls += "run:$inst"
            if (inst == "main") error("boom") else null
        }

        assertEquals(listOf("run:main", "reset", "run:clone"), calls)
        assertEquals(1, result.failures.size)
        assertEquals("main", result.failures.single().instance)
        assertEquals("boom", result.failures.single().error)
    }

    @Test
    fun `single-instance plan does not invoke resetBetween`() {
        val calls = mutableListOf<String>()
        val result = runRound(
            instances = roundPlan(false),
            resetBetween = { calls += "reset" },
        ) { inst ->
            calls += "run:$inst"
            null
        }

        assertEquals(listOf("run:main"), calls)
        assertTrue(result.allOk)
    }
}
