package dev.phoneagent.core

import dev.phoneagent.core.progress.Progress
import dev.phoneagent.core.progress.ProgressKey
import dev.phoneagent.core.progress.ProgressStore
import kotlin.test.Test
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
}
