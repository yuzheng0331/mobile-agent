package dev.phoneagent.app.site

import android.content.Context

class PrefsMarkerTasks(context: Context) {
    private val prefs = context.getSharedPreferences("submission_marker_tasks", Context.MODE_PRIVATE)
    fun load(): Set<String> = prefs.getStringSet("tasks", emptySet()).orEmpty().toSet()
    fun add(taskId: String) {
        prefs.edit().putStringSet("tasks", load() + taskId).apply()
    }
}
