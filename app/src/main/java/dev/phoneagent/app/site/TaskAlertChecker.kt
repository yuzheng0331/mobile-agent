package dev.phoneagent.app.site

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import dev.phoneagent.core.site.Client
import dev.phoneagent.core.site.SiteHttp
import dev.phoneagent.core.site.Task
import dev.phoneagent.core.site.TaskBadgeState
import dev.phoneagent.core.site.activeTaskIds
import dev.phoneagent.core.site.markTasksRead
import dev.phoneagent.core.site.reconcileActiveTasks
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * Coordinates background checks for newly published active site tasks and updates [TaskBadgeStore].
 *
 * Uses the existing [Client] + [SiteHttp] + [UrlConnectionTransport] (no new endpoints, I1 intact).
 * Serializes session refresh with [MainActivity] via [sessionLock] to avoid refresh-token rotation races.
 */
object TaskAlertChecker {
    private const val TAG = "PhoneAgent.TaskAlert"

    /** Process-wide lock shared with MainActivity when refreshing/using the rotating site session. */
    val sessionLock = Any()

    private val stateLock = Any()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val pendingRuns = AtomicInteger(0)
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "task-alert-check").apply { isDaemon = true }
    }

    /** Optional foreground UI callback (set by MainActivity in onResume, cleared in onPause). */
    @Volatile
    var onBadgeChanged: (() -> Unit)? = null

    /** Current unread new active task count to show on the UI badge; always 0 when not logged in. */
    fun pendingCount(context: Context): Int {
        val app = context.applicationContext
        if (SiteConfigStore(app).load() == null) return 0
        val session = PrefsSessionStore(app).load() ?: return 0
        synchronized(stateLock) {
            val store = TaskBadgeStore(app)
            if (store.userId() != session.userId) return 0
            return store.load().pendingCount
        }
    }

    /** Marks all currently pending (and optional extra [activeIds]) tasks as seen and clears the badge. */
    fun markRead(context: Context, activeIds: Set<String> = emptySet()) {
        val app = context.applicationContext
        synchronized(stateLock) {
            val session = PrefsSessionStore(app).load()
            if (session == null) {
                TaskBadgeNotifier.sync(app, 0)
                return
            }
            val store = TaskBadgeStore(app)
            val current = if (store.userId() == session.userId) store.load() else TaskBadgeState()
            val updated = markTasksRead(current, activeIds)
            store.save(session.userId, updated)
            TaskBadgeNotifier.sync(app, updated.pendingCount)
        }
        notifyBadgeChanged()
    }

    /** Resets badge state on explicit login / account switch / logout. */
    fun reset(context: Context, userId: String? = null) {
        val app = context.applicationContext
        synchronized(stateLock) {
            TaskBadgeStore(app).reset(userId)
            TaskBadgeNotifier.sync(app, 0)
        }
        notifyBadgeChanged()
    }

    /** Keeps stored badge state aligned with the currently logged-in user (clears when logged out or switched). */
    fun syncUser(context: Context, userId: String?) {
        val app = context.applicationContext
        var changed = false
        synchronized(stateLock) {
            val store = TaskBadgeStore(app)
            val storedUser = store.userId()
            if (userId == null) {
                val state = store.load()
                if (storedUser != null || state.initialized || state.pendingCount > 0 || state.seenIds.isNotEmpty()) {
                    store.reset(null)
                    changed = true
                }
            } else if (storedUser != null && storedUser != userId) {
                store.reset(userId)
                changed = true
            }
            TaskBadgeNotifier.sync(app, if (userId == null) 0 else pendingCount(app))
        }
        if (changed) notifyBadgeChanged()
    }

    /**
     * Runs a background check on the dedicated single-thread executor.
     *
     * When [forceQueue] is false, duplicate concurrent triggers are coalesced so repeated broadcasts
     * do not spam the site API. [onDone] is always invoked (on the caller or worker thread).
     */
    fun checkAsync(
        context: Context,
        reason: String,
        forceQueue: Boolean = false,
        onDone: (() -> Unit)? = null,
    ) {
        val app = context.applicationContext
        if (forceQueue) {
            pendingRuns.incrementAndGet()
        } else if (!pendingRuns.compareAndSet(0, 1)) {
            onDone?.invoke()
            return
        }
        executor.execute {
            try {
                checkSync(app, reason)
            } catch (t: Throwable) {
                Log.w(TAG, "task check ($reason) crashed: ${t.message}")
            } finally {
                pendingRuns.decrementAndGet()
                onDone?.invoke()
            }
        }
    }

    /**
     * Synchronously queries active tasks from the site (must be called off the main thread).
     * Does not light the badge or alter `seen` when not logged in or on any network/auth error.
     */
    fun checkSync(context: Context, reason: String = "manual"): Boolean {
        val app = context.applicationContext
        val config = SiteConfigStore(app).load() ?: return false
        val sessionStore = PrefsSessionStore(app)
        if (sessionStore.load() == null) return false

        val fetched: Result<List<Task>>
        val checkedUserId: String
        var sessionRefreshed = false
        synchronized(sessionLock) {
            val currentSession = sessionStore.load() ?: return false
            checkedUserId = currentSession.userId
            val transport = UrlConnectionTransport()
            val client = Client(config.base, config.domain, transport, config.anonKey)
            val site = SiteHttp(client, currentSession, sessionStore, transport)

            var alreadyRefreshed = false
            if (site.current().expiresAtMs <= System.currentTimeMillis()) {
                alreadyRefreshed = true
                if (!site.refreshNow()) {
                    Log.w(TAG, "task check ($reason): access token expired and refresh failed")
                    return false
                }
            }
            var result = client.tasks(site.current())
            if (result.isFailure && !alreadyRefreshed && site.refreshNow()) {
                result = client.tasks(site.current())
            }
            sessionRefreshed = site.current().refreshToken != currentSession.refreshToken
            fetched = result
        }

        val tasks = fetched.getOrNull()
        if (tasks == null) {
            Log.w(TAG, "task check ($reason) failed: ${fetched.exceptionOrNull()?.message}")
            if (sessionRefreshed) notifyBadgeChanged()
            return false
        }

        val activeIds = activeTaskIds(tasks)
        var saved = false
        synchronized(stateLock) {
            val liveSession = PrefsSessionStore(app).load()
            if (liveSession == null || liveSession.userId != checkedUserId) return false
            val badgeStore = TaskBadgeStore(app)
            val current = if (badgeStore.userId() == checkedUserId) badgeStore.load() else TaskBadgeState()
            val next = reconcileActiveTasks(current, activeIds)
            badgeStore.save(checkedUserId, next)
            TaskBadgeNotifier.sync(app, next.pendingCount)
            saved = true
            Log.i(TAG, "task check ($reason): active=${activeIds.size}, seen=${next.seenIds.size}, pending=${next.pendingCount}")
        }
        if (saved || sessionRefreshed) {
            notifyBadgeChanged()
        }
        return saved
    }

    private fun notifyBadgeChanged() {
        mainHandler.post {
            onBadgeChanged?.invoke()
        }
    }
}
