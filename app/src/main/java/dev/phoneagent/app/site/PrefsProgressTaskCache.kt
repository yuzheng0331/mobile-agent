package dev.phoneagent.app.site

import android.content.Context
import dev.phoneagent.core.run.ProgressTaskInfo
import dev.phoneagent.core.run.mergeProgressTaskInfo
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Display metadata only; never used to select or execute tasks. */
class PrefsProgressTaskCache(context: Context) {
    private val prefs = context.getSharedPreferences("progress_task_names", Context.MODE_PRIVATE)

    fun load(): List<ProgressTaskInfo> = runCatching {
        Json.decodeFromString<List<ProgressTaskInfo>>(prefs.getString("tasks", "[]") ?: "[]")
    }.getOrDefault(emptyList())

    fun save(tasks: List<ProgressTaskInfo>) {
        prefs.edit().putString("tasks", Json.encodeToString(mergeProgressTaskInfo(load(), tasks))).apply()
    }
}
