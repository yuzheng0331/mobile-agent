package dev.phoneagent.core

import dev.phoneagent.core.progress.Progress
import dev.phoneagent.core.progress.ProgressKey
import dev.phoneagent.core.progress.ProgressStore
import dev.phoneagent.core.progress.normalizeLegacyProgressKeys
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** In-memory [ProgressStore]: what the real `SharedPreferences` store would be on a desktop test. */
private class RecordingProgressStore : ProgressStore {
    var saved: Map<String, String> = emptyMap()
    override fun load(): Map<String, String> = saved
    override fun save(all: Map<String, String>) {
        saved = all
    }
}

class ProgressTest {
    @Test
    fun `empty store is never done`() {
        val progress = Progress(RecordingProgressStore())
        assertFalse(progress.isDone(ProgressKey("plat-a", "acc-1", "task-1")))
    }

    @Test
    fun `uploaded is done`() {
        val progress = Progress(RecordingProgressStore())
        val key = ProgressKey("plat-a", "acc-1", "task-1")
        progress.mark(key, "uploaded")
        assertTrue(progress.isDone(key))
    }

    @Test
    fun `failed is not done`() {
        val progress = Progress(RecordingProgressStore())
        val key = ProgressKey("plat-a", "acc-1", "task-1")
        progress.mark(key, "failed")
        assertFalse(progress.isDone(key))
    }

    @Test
    fun `different keys do not affect each other, and a new Progress on the same store reads them back`() {
        val store = RecordingProgressStore()
        val a = ProgressKey("plat-a", "acc-1", "task-1")
        val b = ProgressKey("plat-a", "acc-2", "task-1")
        val c = ProgressKey("plat-b", "acc-1", "task-1")
        Progress(store).mark(a, "uploaded")
        Progress(store).mark(b, "failed")

        val reloaded = Progress(store)
        assertTrue(reloaded.isDone(a))
        assertFalse(reloaded.isDone(b))
        assertFalse(reloaded.isDone(c))
    }

    @Test
    fun `pipe in account or task id does not cross keys`() {
        val store = RecordingProgressStore()
        val splitInAccount = ProgressKey("plat-a", "acc|1", "task")
        val splitInTaskId = ProgressKey("plat-a", "acc", "1|task")
        Progress(store).mark(splitInAccount, "uploaded")

        val reloaded = Progress(store)
        assertTrue(reloaded.isDone(splitInAccount))
        assertFalse(reloaded.isDone(splitInTaskId))
    }

    @Test
    fun `same account on different instances tracks independent progress`() {
        val store = RecordingProgressStore()
        val mainKey = ProgressKey("小红书", "苍梧", "task-1", "main")
        val cloneKey = ProgressKey("小红书", "苍梧", "task-1", "clone")
        val autoKey = ProgressKey("小红书", "苍梧", "task-1", "auto")

        assertEquals("小红书|main|苍梧|task-1", mainKey.serialize())
        assertEquals("小红书|clone|苍梧|task-1", cloneKey.serialize())

        Progress(store).mark(mainKey, "uploaded")

        val reloaded = Progress(store)
        assertTrue(reloaded.isDone(mainKey))
        assertFalse(reloaded.isDone(cloneKey))
        assertFalse(reloaded.isDone(autoKey))

        reloaded.mark(cloneKey, "uploaded")
        assertEquals(2, store.saved.size)
        assertTrue(Progress(store).isDone(mainKey))
        assertTrue(Progress(store).isDone(cloneKey))
    }

    @Test
    fun `default or empty instance matches legacy serialized key`() {
        val legacyStore = RecordingProgressStore().apply {
            saved = mapOf("小红书|苍梧|task-1" to "uploaded")
        }
        val defaultKey = ProgressKey("小红书", "苍梧", "task-1")
        val emptyKey = ProgressKey("小红书", "苍梧", "task-1", "")
        val mainKey = ProgressKey("小红书", "苍梧", "task-1", "main")

        assertEquals("小红书|苍梧|task-1", defaultKey.serialize())
        assertEquals(defaultKey.serialize(), emptyKey.serialize())

        val progress = Progress(legacyStore)
        assertTrue(progress.isDone(defaultKey))
        assertTrue(progress.isDone(emptyKey))
        assertFalse(progress.isDone(mainKey))
    }

    @Test
    fun `serialize escapes both pipe and middle dot across all fields`() {
        val key = ProgressKey("plat|a·1", "acc|1·x", "task|2·y", "inst|0·z")
        val serialized = key.serialize()
        assertEquals("plat_a_1|inst_0_z|acc_1_x|task_2_y", serialized)
        assertFalse('·' in serialized)
        assertEquals(3, serialized.count { it == '|' })

        val store = RecordingProgressStore()
        val dotInAccount = ProgressKey("plat", "acc·1", "task", "main")
        val dotInTask = ProgressKey("plat", "acc", "1·task", "main")
        val pipeInInstance = ProgressKey("plat", "acc", "task", "main|x")
        val pipeInAccount = ProgressKey("plat", "x|acc", "task", "main")
        Progress(store).mark(dotInAccount, "uploaded")
        Progress(store).mark(pipeInInstance, "uploaded")

        val reloaded = Progress(store)
        assertTrue(reloaded.isDone(dotInAccount))
        assertFalse(reloaded.isDone(dotInTask))
        assertTrue(reloaded.isDone(pipeInInstance))
        assertFalse(reloaded.isDone(pipeInAccount))
    }

    @Test
    fun `normalizeLegacyProgressKeys converts 3-segment legacy keys to 4-segment main keys`() {
        val raw = mapOf(
            "小红书|凤栖|946b5715" to "uploaded",
            "小红书|凤|946b5715" to "failed",
        )
        val normalized = normalizeLegacyProgressKeys(raw)
        assertEquals(
            mapOf(
                "小红书|main|凤栖|946b5715" to "uploaded",
                "小红书|main|凤|946b5715" to "failed",
            ),
            normalized,
        )
    }

    @Test
    fun `normalizeLegacyProgressKeys leaves 4-segment and longer keys unchanged`() {
        val raw = mapOf(
            "小红书|main|凤栖|946b5715" to "uploaded",
            "小红书|clone|凤栖|946b5715" to "failed",
            "a|b|c|d|e" to "uploaded",
        )
        assertEquals(raw, normalizeLegacyProgressKeys(raw))
    }

    @Test
    fun `normalized store reports isDone true when legacy and new keys collide`() {
        val legacyUploadedFirst = object : ProgressStore {
            override fun load(): Map<String, String> = normalizeLegacyProgressKeys(
                linkedMapOf(
                    "小红书|凤栖|946b5715" to "uploaded",
                    "小红书|main|凤栖|946b5715" to "failed",
                )
            )
            override fun save(all: Map<String, String>) = Unit
        }
        val newUploadedSecond = object : ProgressStore {
            override fun load(): Map<String, String> = normalizeLegacyProgressKeys(
                linkedMapOf(
                    "小红书|凤栖|946b5715" to "failed",
                    "小红书|main|凤栖|946b5715" to "uploaded",
                )
            )
            override fun save(all: Map<String, String>) = Unit
        }
        val key = ProgressKey("小红书", "凤栖", "946b5715", "main")
        assertTrue(Progress(legacyUploadedFirst).isDone(key))
        assertTrue(Progress(newUploadedSecond).isDone(key))
    }
}
