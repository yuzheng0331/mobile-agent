package dev.phoneagent.app.site

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager

/**
 * Event-driven check triggers for newly published site tasks:
 * - BOOT_COMPLETED: reschedules the hourly JobScheduler job and attempts one check.
 * - USER_PRESENT / ACTION_POWER_CONNECTED / CONNECTIVITY_CHANGE: triggers a lightweight check.
 *
 * On Android 14+, some implicit broadcasts may not be delivered to static receivers; the hourly
 * [TaskPollJobService] and MainActivity.onResume cover those cases.
 */
class TaskAlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in ALLOWED_ACTIONS) return
        val app = context.applicationContext

        if (action == Intent.ACTION_BOOT_COMPLETED) {
            TaskPollScheduler.schedule(app, force = true)
        }
        if (action == CONNECTIVITY_ACTION && !hasActiveNetwork(app)) return
        if (SiteConfigStore(app).load() == null || PrefsSessionStore(app).load() == null) return

        val pending = goAsync()
        try {
            TaskAlertChecker.checkAsync(app, reason = action) {
                pending.finish()
            }
        } catch (_: Throwable) {
            pending.finish()
        }
    }

    private fun hasActiveNetwork(context: Context): Boolean = runCatching {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return true
        cm.activeNetwork != null
    }.getOrDefault(true)

    private companion object {
        @Suppress("DEPRECATION")
        const val CONNECTIVITY_ACTION = ConnectivityManager.CONNECTIVITY_ACTION

        val ALLOWED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_USER_PRESENT,
            Intent.ACTION_POWER_CONNECTED,
            CONNECTIVITY_ACTION,
        )
    }
}
