package dev.phoneagent.app.site

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.util.Log
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Hourly background fallback using the platform [JobScheduler] (no WorkManager or extra deps).
 * Runs with NETWORK_TYPE_ANY and persists across reboots (with BOOT_COMPLETED reschedule backup).
 */
class TaskPollJobService : JobService() {
    private val stopped = AtomicBoolean(false)

    override fun onStartJob(params: JobParameters): Boolean {
        stopped.set(false)
        TaskAlertChecker.checkAsync(applicationContext, reason = "job_periodic") {
            if (!stopped.get()) {
                runCatching { jobFinished(params, false) }
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        stopped.set(true)
        return false
    }
}

object TaskPollScheduler {
    private const val TAG = "PhoneAgent.TaskPoll"
    const val JOB_ID = 43010
    const val POLL_INTERVAL_MS = 3_600_000L

    /**
     * Schedules the 1-hour periodic [TaskPollJobService].
     * When [force] is false, leaves an existing pending job untouched so the periodic timer isn't reset.
     */
    fun schedule(context: Context, force: Boolean = false): Boolean {
        val app = context.applicationContext
        val scheduler = app.getSystemService(JobScheduler::class.java) ?: return false
        if (!force && scheduler.getPendingJob(JOB_ID) != null) return true
        val info = JobInfo.Builder(JOB_ID, ComponentName(app, TaskPollJobService::class.java))
            .setPeriodic(POLL_INTERVAL_MS)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPersisted(true)
            .build()
        return runCatching {
            val result = scheduler.schedule(info)
            val ok = result == JobScheduler.RESULT_SUCCESS
            Log.i(TAG, "schedule periodic task poll (force=$force): ${if (ok) "ok" else "failed($result)"}")
            ok
        }.onFailure { e ->
            Log.w(TAG, "schedule periodic task poll error: ${e.message}")
        }.getOrDefault(false)
    }
}
