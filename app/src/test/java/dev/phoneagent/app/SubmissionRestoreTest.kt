package dev.phoneagent.app

import dev.phoneagent.app.site.submissionRestorePlan
import dev.phoneagent.app.site.submissionTaskId
import dev.phoneagent.core.progress.Progress
import dev.phoneagent.core.progress.ProgressKey
import dev.phoneagent.core.progress.ProgressStore
import dev.phoneagent.core.site.Submission
import dev.phoneagent.core.site.submissionMarker
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SubmissionRestoreTest {
    @Test fun restoresMarkedKeysAndGroupsUnmatchedIds() {
        val marker = submissionMarker("小红书", "clone", "账号一")
        val plan = submissionRestorePlan(listOf(
            Submission("marked", "https://site.test/proofs/$marker/a.png"),
            Submission("marked", "https://site.test/proofs/$marker/a.png"),
            Submission(" TaSk ", "old/image.png"),
            Submission("task", "/m-invalid/a.png"),
            Submission("TASK", "%%%"),
            Submission("marked", "legacy.png"),
            Submission(" ", "legacy.png"),
        ))
        val key = ProgressKey("小红书", "账号一", "marked", "clone")
        assertEquals(listOf(key), plan.keys)
        assertEquals(mapOf("task" to 3, "marked" to 1), plan.unmatched)
        assertEquals(3, plan.unmatched[submissionTaskId(" TASK ")])
        val store = object : ProgressStore {
            var entries = mapOf("local" to "uploaded")
            override fun load() = entries
            override fun save(all: Map<String, String>) { entries = all }
        }
        val progress = Progress(store)
        plan.keys.forEach { progress.mark(it, "uploaded") }
        assertTrue(progress.isDone(key))
        assertEquals("uploaded", progress.snapshot()["local"])
    }

    @Test fun emptySuccessfulFetchClearsUnmatchedProjection() {
        val plan = submissionRestorePlan(emptyList())
        assertTrue(plan.keys.isEmpty())
        assertTrue(plan.unmatched.isEmpty())
    }
}
