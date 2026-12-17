package dev.phoneagent.core

import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.progress.Progress
import dev.phoneagent.core.progress.ProgressStore
import dev.phoneagent.core.run.Box
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.Proof
import dev.phoneagent.core.run.RunObserver
import dev.phoneagent.core.run.Runner
import dev.phoneagent.core.run.StepTrace
import dev.phoneagent.core.run.UiNode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RunnerCancelTest {

    private class MemoryProgressStore : ProgressStore {
        private var data: Map<String, String> = emptyMap()
        override fun load(): Map<String, String> = data
        override fun save(all: Map<String, String>) { data = all }
    }

    @Test
    fun `cancel before step stops without writing progress or submitting proof`() {
        val pack = Packs.parse(
            """
            {
              "schemaVersion": 1,
              "id": "cancel-before-step",
              "requires": ["test.app"],
              "steps": [
                { "do": "tap", "target": { "intent": "按钮", "find": [{ "text": "开始" }] }, "timeoutMs": 3000 },
                { "do": "submitProof", "with": { "taskId": "task-1" } },
                { "do": "progressDone", "with": { "platform": "小红书", "instance": "main", "account": "号A", "task": "task-1" } }
              ]
            }
            """.trimIndent(),
        )
        val screen = Frame(
            "test.app",
            UiNode(children = listOf(UiNode(text = "开始", clickable = true, bounds = Box(10, 10, 100, 60)))),
        )
        val device = FakeDevice(screen, actionsChangeScreen = false)
        val progress = Progress(MemoryProgressStore())
        var proofCalls = 0
        val proof = object : Proof {
            override fun submit(taskId: String): Result<String> {
                proofCalls++
                return Result.success("proof-$taskId")
            }
        }
        var stop = false
        val observed = mutableListOf<StepTrace>()
        val result = Runner(
            device = device,
            proof = proof,
            progress = progress,
            observer = RunObserver { trace ->
                observed += trace
                if (trace.index == 0 && trace.action == "tap") stop = true
            },
            cancel = { stop },
        ).run(pack)

        assertFalse(result.ok)
        assertEquals("已手动停止（第 2 步前）", result.reason)
        assertEquals(listOf("tap"), device.actions)
        assertEquals(0, proofCalls)
        assertTrue(progress.snapshot().isEmpty())
        assertEquals("已手动停止", result.steps.last().note)
        assertEquals("已手动停止", observed.last().note)
    }

    @Test
    fun `cancel during waitFor stops early without retrying writing progress or submitting proof`() {
        val pack = Packs.parse(
            """
            {
              "schemaVersion": 1,
              "id": "cancel-during-wait",
              "requires": ["test.app"],
              "steps": [
                {
                  "do": "tap",
                  "target": { "intent": "不会出现的按钮", "find": [{ "text": "永不出现" }] },
                  "timeoutMs": 15000,
                  "maxRetry": 3,
                  "onStuck": "skip"
                },
                { "do": "submitProof", "with": { "taskId": "task-2" } },
                { "do": "progressDone", "with": { "platform": "小红书", "instance": "main", "account": "号A", "task": "task-2" } }
              ]
            }
            """.trimIndent(),
        )
        val screen = Frame(
            "test.app",
            UiNode(children = listOf(UiNode(text = "加载中", bounds = Box(10, 10, 200, 60)))),
        )
        val device = FakeDevice(screen, actionsChangeScreen = false)
        val progress = Progress(MemoryProgressStore())
        var proofCalls = 0
        val proof = object : Proof {
            override fun submit(taskId: String): Result<String> {
                proofCalls++
                return Result.success("proof-$taskId")
            }
        }
        var stuckCalls = 0
        val observed = mutableListOf<StepTrace>()
        val result = Runner(
            device = device,
            proof = proof,
            progress = progress,
            observer = object : RunObserver {
                override fun onStep(trace: StepTrace) { observed += trace }
                override fun onStuck(reason: String) { stuckCalls++ }
            },
            cancel = { device.nowMs() >= 600L },
        ).run(pack)

        assertFalse(result.ok)
        assertTrue(result.reason?.startsWith("已手动停止") == true, "unexpected reason: ${result.reason}")
        assertTrue(device.nowMs() < 5_000L, "waitFor should exit early, took ${device.nowMs()}ms")
        assertTrue(device.actions.isEmpty())
        assertEquals(0, stuckCalls)
        assertEquals(0, proofCalls)
        assertTrue(progress.snapshot().isEmpty())
        assertEquals("已手动停止", result.steps.last().note)
        assertEquals("已手动停止", observed.last().note)
    }
}
