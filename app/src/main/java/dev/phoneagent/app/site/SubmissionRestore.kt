package dev.phoneagent.app.site

import android.content.Context
import dev.phoneagent.core.progress.Progress
import dev.phoneagent.core.progress.ProgressKey
import dev.phoneagent.core.site.Client
import dev.phoneagent.core.site.SiteHttp
import dev.phoneagent.core.site.Submission
import dev.phoneagent.core.site.progressKey
import java.util.Locale
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

internal fun submissionTaskId(id: String): String = id.trim().lowercase(Locale.ROOT)

internal data class SubmissionRestorePlan(
    val keys: List<ProgressKey>,
    val unmatched: Map<String, Int>,
)

internal fun submissionRestorePlan(submissions: List<Submission>): SubmissionRestorePlan {
    val keys = mutableListOf<ProgressKey>()
    val unmatched = linkedMapOf<String, Int>()
    for (submission in submissions) {
        val key = submission.progressKey()
        if (key != null) keys += key.copy(taskId = key.taskId.trim())
        else {
            val id = submissionTaskId(submission.taskId)
            if (id.isNotEmpty()) unmatched[id] = (unmatched[id] ?: 0) + 1
        }
    }
    return SubmissionRestorePlan(keys.distinct(), unmatched)
}

/** Each successful fetch replaces only this user's unmatched counts. */
class PrefsUnmatchedSubmissions(context: Context) {
    private val prefs = context.getSharedPreferences("unmatched_submissions", Context.MODE_PRIVATE)
    fun load(userId: String): Map<String, Int> = runCatching {
        Json.parseToJsonElement(prefs.getString(userId, "{}")!!).jsonObject
            .mapValues { it.value.jsonPrimitive.content.toInt() }
    }.getOrDefault(emptyMap())

    fun save(userId: String, counts: Map<String, Int>) {
        prefs.edit().putString(userId, JsonObject(counts.mapValues { JsonPrimitive(it.value) }).toString()).apply()
    }
}

object SubmissionRestore {
    /** Call on a worker; share the rotating-session lock with task checks and login. */
    fun sync(context: Context): Boolean = synchronized(TaskAlertChecker.sessionLock) {
        val app = context.applicationContext
        val config = SiteConfigStore(app).load() ?: return false
        val store = PrefsSessionStore(app)
        val session = store.load() ?: return false
        val transport = UrlConnectionTransport()
        val client = Client(config.base, config.domain, transport, config.anonKey)
        val site = SiteHttp(client, session, store, transport)
        var refreshed = false
        if (session.expiresAtMs <= System.currentTimeMillis()) {
            refreshed = true
            if (!site.refreshNow()) return false
        }
        var result = client.submissions(site.current())
        if (result.isFailure && !refreshed && site.refreshNow()) result = client.submissions(site.current())
        val submissions = result.getOrNull() ?: return false
        val plan = submissionRestorePlan(submissions)
        val progress = Progress(PrefsProgressStore(app))
        val markers = PrefsMarkerTasks(app)
        for (key in plan.keys) {
            progress.mark(key, "uploaded")
            markers.add(key.taskId)
        }
        PrefsUnmatchedSubmissions(app).save(session.userId, plan.unmatched)
        true
    }
}
