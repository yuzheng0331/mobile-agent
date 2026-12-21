package dev.phoneagent.app.site

import android.content.Context
import dev.phoneagent.core.site.TaskBadgeState

/**
 * SharedPreferences persistence for the new-task badge:
 * stores whether baseline has been initialized, the seen active task IDs, the pending unread IDs,
 * the pending count, and the owning site userId.
 */
class TaskBadgeStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun userId(): String? = prefs.getString(KEY_USER_ID, null)

    fun load(): TaskBadgeState {
        val initialized = prefs.getBoolean(KEY_INITIALIZED, false)
        // Always copy SharedPreferences string sets defensively (Android prohibits mutating the returned instance).
        val seen = prefs.getStringSet(KEY_SEEN_IDS, null)?.toSet().orEmpty()
        val pending = prefs.getStringSet(KEY_PENDING_IDS, null)?.toSet().orEmpty()
        return TaskBadgeState(
            initialized = initialized,
            seenIds = seen,
            pendingIds = pending,
        )
    }

    fun save(userId: String, state: TaskBadgeState) {
        prefs.edit()
            .putString(KEY_USER_ID, userId)
            .putBoolean(KEY_INITIALIZED, state.initialized)
            .putStringSet(KEY_SEEN_IDS, HashSet(state.seenIds))
            .putStringSet(KEY_PENDING_IDS, HashSet(state.pendingIds))
            .putInt(KEY_PENDING_COUNT, state.pendingCount)
            .apply()
    }

    fun reset(userId: String? = null) {
        val editor = prefs.edit()
            .putBoolean(KEY_INITIALIZED, false)
            .putStringSet(KEY_SEEN_IDS, emptySet())
            .putStringSet(KEY_PENDING_IDS, emptySet())
            .putInt(KEY_PENDING_COUNT, 0)
        if (userId == null) editor.remove(KEY_USER_ID) else editor.putString(KEY_USER_ID, userId)
        editor.apply()
    }

    private companion object {
        const val PREFS_NAME = "task_alert_badge"
        const val KEY_USER_ID = "user_id"
        const val KEY_INITIALIZED = "initialized"
        const val KEY_SEEN_IDS = "seen_ids"
        const val KEY_PENDING_IDS = "pending_ids"
        const val KEY_PENDING_COUNT = "pending_count"
    }
}
