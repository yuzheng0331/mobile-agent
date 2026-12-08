package dev.phoneagent.core.run

/** System package for Android / OEM dual-app intent resolver (e.g. vivo DoubleAppResolverActivity). */
const val INTENT_RESOLVER_PACKAGE = "com.android.intentresolver"

/**
 * Whether [foreground] shows either the requested [packageName] or the system intent resolver.
 * Returning early on the resolver hands selection off to the caller instead of burning the full
 * launch timeout.
 */
fun isLaunchReady(foreground: String?, packageName: String): Boolean =
    foreground == packageName || foreground == INTENT_RESOLVER_PACKAGE

/**
 * Polls [foreground] every [pollMs] until [packageName] or [INTENT_RESOLVER_PACKAGE] is in front,
 * or [timeoutMs] elapses.
 */
fun awaitLaunchReady(
    packageName: String,
    foreground: () -> String?,
    nowMs: () -> Long,
    sleep: (Long) -> Unit = Thread::sleep,
    timeoutMs: Long = 1_500L,
    pollMs: Long = 150L,
): Boolean {
    val deadline = nowMs() + timeoutMs
    while (true) {
        if (isLaunchReady(foreground(), packageName)) return true
        val remaining = deadline - nowMs()
        if (remaining <= 0) return false
        sleep(minOf(pollMs, remaining))
    }
}
