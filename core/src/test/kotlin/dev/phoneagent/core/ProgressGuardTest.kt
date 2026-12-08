package dev.phoneagent.core

import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.pack.Step
import dev.phoneagent.core.pack.validate
import dev.phoneagent.core.progress.Progress
import dev.phoneagent.core.progress.ProgressStore
import dev.phoneagent.core.run.Runner
import java.io.File
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.RunObserver
import dev.phoneagent.core.run.StepTrace
import dev.phoneagent.core.run.UiNode
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 进度表接进解释器：`progressGuard` 查、`progressDone` 记。 */
class ProgressGuardTest {
    private val FRAME = Frame("com.example.app", UiNode(text = "x", bounds = dev.phoneagent.core.run.Box(0, 0, 10, 10)))

    private class MemoryStore(var saved: Map<String, String> = emptyMap()) : ProgressStore {
        override fun load(): Map<String, String> = saved
        override fun save(all: Map<String, String>) {
            saved = all
        }
    }

    private fun pack(steps: String) = Packs.parse(
        """{"schemaVersion":1,"id":"t","requires":["com.example.app"],"steps":$steps}"""
    )

    @Test
    fun `a fresh key is not done, and done marks it`() {
        val store = MemoryStore()
        val progress = Progress(store)
        val run = Runner(FakeDevice(FRAME, actionsChangeScreen = false), progress = progress)

        val steps = """[
            {"do":"progressGuard","with":{"platform":"p","account":"a","task":"t"},"save":"d1"},
            {"do":"assert","with":{"expr":"!d1","message":"首次不该算做过"}},
            {"do":"progressDone","with":{"platform":"p","account":"a","task":"t"}},
            {"do":"progressGuard","with":{"platform":"p","account":"a","task":"t"},"save":"d2"},
            {"do":"assert","with":{"expr":"d2","message":"记过之后应该算做过"}}
        ]"""
        val result = run.run(pack(steps))
        assertTrue(result.ok, result.reason)
        assertTrue(store.saved.isNotEmpty(), "store should hold the key")
    }

    @Test
    fun `an already done key is reported before anything happens`() {
        val store = MemoryStore()
        val progress = Progress(store)
        val run = Runner(FakeDevice(FRAME, actionsChangeScreen = false), progress = progress)
        run.run(pack("""[{"do":"progressDone","with":{"platform":"p","account":"a","task":"t"}}]"""))

        val second = Runner(FakeDevice(FRAME, actionsChangeScreen = false), progress = progress)
            .run(pack("""[
                {"do":"progressGuard","with":{"platform":"p","account":"a","task":"t"},"save":"d"},
                {"do":"assert","with":{"expr":"d","message":"第二轮应该看到已做过"}}
            ]"""))
        assertTrue(second.ok, second.reason)
    }

    @Test
    fun `without a progress table the guard says not done`() {
        val run = Runner(FakeDevice(FRAME, actionsChangeScreen = false))
        val result = run.run(pack("""[
            {"do":"progressGuard","with":{"platform":"p","account":"a","task":"t"},"save":"d"},
            {"do":"assert","with":{"expr":"!d","message":"没有进度表时不该当成做过"}}
        ]"""))
        assertTrue(result.ok, result.reason)
        assertFalse(result.ok && false)
    }

    @Test
    fun `progressGuard records trace note when key is constructible`() {
        val store = MemoryStore()
        val progress = Progress(store)
        val observed = mutableListOf<StepTrace>()
        val run = Runner(FakeDevice(FRAME, actionsChangeScreen = false), observer = RunObserver { observed += it }, progress = progress)

        val steps = """[
            {"do":"progressGuard","with":{"platform":"小红书","account":"苍梧","task":"946b5715"},"save":"d1"},
            {"do":"progressDone","with":{"platform":"小红书","account":"苍梧","task":"946b5715"}},
            {"do":"progressGuard","with":{"platform":"小红书","account":"苍梧","task":"946b5715"},"save":"d2"}
        ]"""
        val result = run.run(pack(steps))
        assertTrue(result.ok, result.reason)
        assertEquals(2, result.steps.size)
        assertEquals(result.steps, observed)
        assertEquals("progressGuard", result.steps[0].action)
        assertEquals("key=小红书|苍梧|946b5715 done=false", result.steps[0].note)
        assertEquals("progressGuard", result.steps[1].action)
        assertEquals("key=小红书|苍梧|946b5715 done=true", result.steps[1].note)
    }

    @Test
    fun `progressGuard records trace note with key=null when key cannot be constructed`() {
        val observed = mutableListOf<StepTrace>()
        val run = Runner(FakeDevice(FRAME, actionsChangeScreen = false), observer = RunObserver { observed += it })

        val steps = """[
            {"do":"progressGuard","with":{"platform":"小红书","account":"","task":"946b5715"},"save":"d1"},
            {"do":"progressGuard","with":{"platform":"小红书"},"save":"d2"}
        ]"""
        val result = run.run(pack(steps))
        assertTrue(result.ok, result.reason)
        assertEquals(2, result.steps.size)
        assertEquals(result.steps, observed)
        assertEquals("progressGuard", result.steps[0].action)
        assertEquals("key=null done=false", result.steps[0].note)
        assertEquals("progressGuard", result.steps[1].action)
        assertEquals("key=null done=false", result.steps[1].note)
    }

    @Test
    fun `progressGuard and progressDone isolate same account across instances via template`() {
        val store = MemoryStore()
        val progress = Progress(store)
        val pack = pack("""[
            {"do":"progressGuard","with":{"platform":"小红书","instance":"{task.inst}","account":"苍梧","task":"946b5715"},"save":"d1"},
            {"do":"assert","with":{"expr":"!d1","message":"首次不应算做过"}},
            {"do":"progressDone","with":{"platform":"小红书","instance":"{task.inst}","account":"苍梧","task":"946b5715"}},
            {"do":"progressGuard","with":{"platform":"小红书","instance":"{task.inst}","account":"苍梧","task":"946b5715"},"save":"d2"},
            {"do":"assert","with":{"expr":"d2","message":"当前实例记过后应算做过"}}
        ]""")

        val mainRun = Runner(
            FakeDevice(FRAME, actionsChangeScreen = false),
            progress = progress,
            initial = mapOf("task" to buildJsonObject { put("inst", "main") }),
        ).run(pack)
        assertTrue(mainRun.ok, mainRun.reason)
        assertEquals("key=小红书|main|苍梧|946b5715 done=false", mainRun.steps[0].note)
        assertEquals("key=小红书|main|苍梧|946b5715 done=true", mainRun.steps[1].note)

        val cloneRun = Runner(
            FakeDevice(FRAME, actionsChangeScreen = false),
            progress = progress,
            initial = mapOf("task" to buildJsonObject { put("inst", "clone") }),
        ).run(pack)
        assertTrue(cloneRun.ok, cloneRun.reason)
        assertEquals("key=小红书|clone|苍梧|946b5715 done=false", cloneRun.steps[0].note)
        assertEquals("key=小红书|clone|苍梧|946b5715 done=true", cloneRun.steps[1].note)
        assertEquals(setOf("小红书|main|苍梧|946b5715", "小红书|clone|苍梧|946b5715"), store.saved.keys)
    }

    @Test
    fun `xhs-task pack validates and passes task inst to progress steps`() {
        val dir = listOf(File("../packs"), File("packs")).first { it.isDirectory }
        val xhsTask = Packs.parse(File(dir, "xhs-task.json").readText())
        assertEquals(emptyList(), validate(xhsTask))

        fun allSteps(steps: List<Step>): List<Step> = steps.flatMap { step ->
            listOf(step) + allSteps(step.then.orEmpty()) + allSteps(step.body.orEmpty())
        }
        val progressSteps = allSteps(xhsTask.steps).filter { it.action == "progressGuard" || it.action == "progressDone" }
        assertEquals(4, progressSteps.size)
        progressSteps.forEach { step ->
            assertEquals(JsonPrimitive("{task.inst}"), step.with["instance"])
        }
    }
}
