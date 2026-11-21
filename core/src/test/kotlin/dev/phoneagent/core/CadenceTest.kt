package dev.phoneagent.core

import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.run.Box
import dev.phoneagent.core.run.Cadence
import dev.phoneagent.core.run.CadenceParams
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.Proof
import dev.phoneagent.core.run.Runner
import dev.phoneagent.core.run.UiNode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Proof double that always succeeds: submitProof just needs somewhere to go. */
private class CountingProof : Proof {
    override fun submit(taskId: String) = Result.success("sub-1")
}

/** T-021: no real clock, no real sleep — [Cadence]/[CadenceParams] draws are pure, [sleep] is a recording lambda. */
class CadenceTest {
    @Test
    fun `same installUuid gives the same four params twice`() {
        val a = CadenceParams("install-fixed")
        val b = CadenceParams("install-fixed")
        assertEquals(a.taskMeanMs, b.taskMeanMs)
        assertEquals(a.taskSigma, b.taskSigma)
        assertEquals(a.phaseMs, b.phaseMs)
    }

    @Test
    fun `20 different UUIDs land in range and are not all the same`() {
        val params = List(20) { CadenceParams("install-$it") }
        assertTrue(params.all { it.taskMeanMs in 1_000L..3_000L }, "taskMeanMs out of range")
        assertTrue(params.all { it.taskSigma in 0.3..0.7 }, "taskSigma out of range")
        assertTrue(params.all { it.phaseMs in 0L..5_000L }, "phaseMs out of range")
        assertTrue(params.map { it.taskMeanMs }.distinct().size >= 5, "too few distinct taskMeanMs")
        assertTrue(params.map { it.taskSigma }.distinct().size >= 5, "too few distinct taskSigma")
        assertTrue(params.map { it.phaseMs }.distinct().size >= 5, "too few distinct phaseMs")
    }

    @Test
    fun `nextActionDelayMs is log-normal, median inside the stated band, not uniform`() {
        val cadence = Cadence(CadenceParams("install-x"), seed = 42L, sleep = {})
        val samples = List(5_000) { cadence.nextActionDelayMs() }.sorted()
        val median = samples[samples.size / 2]
        assertTrue(median in 720L..7_200L, "median=$median outside [0.9*800, 1.2*6000]")
        val diffs = samples.zipWithNext { x, y -> y - x }.sorted()
        val diffMedian = diffs[diffs.size / 2]
        val span = samples.last() - samples.first()
        assertTrue(diffMedian < span / 10, "diffMedian=$diffMedian not far below span/10=${span / 10} -- looks uniform")
    }

    @Test
    fun `nextCommentDelayMs stays within 1000 to 3000 with mean near 2000`() {
        val cadence = Cadence(CadenceParams("install-y"), seed = 7L, sleep = {})
        val samples = List(1_000) { cadence.nextCommentDelayMs() }
        assertTrue(samples.all { it in 1000L..3000L }, "min=${samples.min()} max=${samples.max()}")
        val mean = samples.average()
        assertTrue(mean in 1700.0..2300.0, "mean=$mean outside [1700,2300]")
    }

    @Test
    fun `same seed repeats the first 20 action delays`() {
        val params = CadenceParams("install-z")
        val a = Cadence(params, seed = 1L, sleep = {})
        val b = Cadence(params, seed = 1L, sleep = {})
        val first20A = List(20) { a.nextActionDelayMs() }
        val first20B = List(20) { b.nextActionDelayMs() }
        assertEquals(first20A, first20B)
    }

    @Test
    fun `Runner waits before tap, type, long and submitProof but not before launch, and not at all without a cadence`() {
        val screen = Frame(QQ, UiNode(children = listOf(
            UiNode(text = "A", clickable = true, bounds = Box(0, 0, 100, 100)),
            UiNode(text = "B", clickable = true, bounds = Box(0, 100, 100, 200)),
            UiNode(text = "C", clickable = true, longClickable = true, bounds = Box(0, 200, 100, 300)),
        )))
        val pack = Packs.parse(
            """{"schemaVersion":1,"id":"t","requires":["$QQ"],"steps":[
                {"do":"launch","app":"$QQ"},
                {"do":"tap","target":{"intent":"A","find":[{"text":"A"}]}},
                {"do":"type","target":{"intent":"B","find":[{"text":"B"}]},"with":{"text":"x"}},
                {"do":"long","target":{"intent":"C","find":[{"text":"C"}]}},
                {"do":"submitProof","with":{"taskId":"t-1"}}
            ]}""",
        )

        val waits = mutableListOf<Long>()
        val cadence = Cadence(CadenceParams("install-runner"), seed = 5L, sleep = { waits += it })
        val withCadence = Runner(FakeDevice(screen, actionsChangeScreen = false), proof = CountingProof(), cadence = cadence).run(pack)
        assertTrue(withCadence.ok, withCadence.reason)
        // 5 steps total, only launch is excluded: tap, type, long, submitProof each wait once.
        assertEquals(4, waits.size)

        // No cadence passed: Runner never touches a sleep function at all, so there is nothing to call.
        val withoutCadence = Runner(FakeDevice(screen, actionsChangeScreen = false), proof = CountingProof()).run(pack)
        assertTrue(withoutCadence.ok, withoutCadence.reason)
    }

    @Test
    fun `phase is waited once before the first action`() {
        val slept = mutableListOf<Long>()
        val params = CadenceParams("install-phase")
        val cadence = Cadence(params, seed = 1L, sleep = { slept += it })
        cadence.waitPhase()
        cadence.waitAction()
        assertEquals(params.phaseMs, slept.first())
        assertTrue(slept.size == 2)
    }
}
