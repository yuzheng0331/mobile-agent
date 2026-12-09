package dev.phoneagent.core

import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.pack.validate
import dev.phoneagent.core.progress.Progress
import dev.phoneagent.core.progress.ProgressKey
import dev.phoneagent.core.progress.ProgressStore
import dev.phoneagent.core.run.containerInstances
import dev.phoneagent.core.run.containerRoundSummary
import dev.phoneagent.core.run.parseContainerClones
import dev.phoneagent.core.run.runRound
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private class ContainerMemoryProgressStore : ProgressStore {
    private var data: Map<String, String> = emptyMap()
    override fun load(): Map<String, String> = data
    override fun save(all: Map<String, String>) {
        data = all
    }
}

class ContainerRoundTest {
    @Test
    fun `parseContainerClones returns empty list on blank or separator-only input`() {
        assertEquals(emptyList(), parseContainerClones(""))
        assertEquals(emptyList(), parseContainerClones("   "))
        assertEquals(emptyList(), parseContainerClones(", ， 、 \t\n\u3000"))
    }

    @Test
    fun `parseContainerClones splits by commas ideographic comma and whitespace while dropping empties`() {
        assertEquals(
            listOf("0-小红书", "1-小红书", "2-小红书", "3-小红书"),
            parseContainerClones(" , 0-小红书 ,1-小红书，2-小红书、\n  3-小红书 ,, "),
        )
    }

    @Test
    fun `parseContainerClones deduplicates while preserving first-seen order`() {
        assertEquals(
            listOf("2-小红书", "0-小红书", "1-小红书"),
            parseContainerClones("2-小红书, 0-小红书、2-小红书，1-小红书 0-小红书"),
        )
    }

    @Test
    fun `containerInstances builds container pkg hash clone identifiers in order`() {
        assertEquals(
            listOf("container:info.red.virtual#0-小红书", "container:info.red.virtual#1-小红书"),
            containerInstances("info.red.virtual", listOf("0-小红书", "1-小红书")),
        )
        assertEquals(
            listOf("container:info.red.virtual#1-小红书", "container:info.red.virtual#0-小红书"),
            containerInstances(" info.red.virtual ", listOf(" 1-小红书 ", "", "  ", "0-小红书", "1-小红书")),
        )
        assertEquals(emptyList(), containerInstances("info.red.virtual", emptyList()))
        assertEquals(emptyList(), containerInstances("  ", listOf("0-小红书")))
    }

    @Test
    fun `containerRoundSummary formats per-clone results and continues after single clone failure`() {
        val calls = mutableListOf<String>()
        val instances = containerInstances("info.red.virtual", listOf("0-小红书", "1-小红书", "2-小红书"))
        val result = runRound(
            instances = instances,
            resetBetween = { calls += "reset" },
        ) { inst ->
            calls += "run:$inst"
            if (inst.endsWith("#1-小红书")) "没打开 1-小红书 的详情页" else null
        }

        assertEquals(
            listOf(
                "run:container:info.red.virtual#0-小红书",
                "reset",
                "run:container:info.red.virtual#1-小红书",
                "reset",
                "run:container:info.red.virtual#2-小红书",
            ),
            calls,
        )
        assertFalse(result.allOk)
        assertEquals(
            "容器：0-小红书 ✅、1-小红书 ❌（没打开 1-小红书 的详情页）、2-小红书 ✅",
            containerRoundSummary(result),
        )
    }

    @Test
    fun `container instance keys isolate progress across clones and xhs-container-task validates`() {
        val store = ContainerMemoryProgressStore()
        val progress = Progress(store)
        val instances = containerInstances("info.red.virtual", listOf("0-小红书", "1-小红书"))
        val key0 = ProgressKey(platform = "小红书", account = "同名号", taskId = "task-64", instance = instances[0])
        val key1 = ProgressKey(platform = "小红书", account = "同名号", taskId = "task-64", instance = instances[1])

        progress.mark(key0, "uploaded")
        assertTrue(progress.isDone(key0))
        assertFalse(progress.isDone(key1))
        assertEquals("小红书|container:info.red.virtual#0-小红书|同名号|task-64", key0.serialize())
        assertEquals("小红书|container:info.red.virtual#1-小红书|同名号|task-64", key1.serialize())

        val dir = listOf(File("../packs"), File("packs")).first { it.isDirectory }
        val pack = Packs.parse(File(dir, "xhs-container-task.json").readText())
        assertEquals(emptyList(), validate(pack))
    }
}
