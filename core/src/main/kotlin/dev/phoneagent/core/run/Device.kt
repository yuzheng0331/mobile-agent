package dev.phoneagent.core.run

/** Produces one [Frame] per round: the tree now, the screenshot and OCR when first asked for. */
fun interface Perception {
    fun capture(displayId: Int): Frame
}

/**
 * The phone as the runner sees it. `AgentService` implements it on Android; tests
 * use a scripted fake. Calls may block, so the runner never runs on the UI thread.
 * The device decides which display a run acts on (0, or background mode's virtual display); `capture()`
 * reads that one.
 */
interface Device : Perception {
    override fun capture(displayId: Int): Frame

    fun capture(): Frame = capture(0)

    /** [url] (if given): `Intent(ACTION_VIEW, Uri.parse(url))` scoped to [packageName], instead of its launch intent. */
    fun launch(packageName: String, url: String? = null): Boolean

    /** Launches a specific [instance] directly via its profile/activity; falls back to [launch] by default. */
    fun launchInstance(pkg: String, instance: Instance, url: String? = null): Boolean = launch(pkg, url)

    /** Platform setup and capability checks. Reasons contain no captured UI text. */
    fun prepareInstance(instance: Instance, allowedPackages: List<String>): String? = null
    fun instanceAccessibilityProblem(instance: Instance, allowedPackages: List<String>, launched: Boolean): String? = null

    fun press(target: Target, long: Boolean): Boolean

    /** Clicks [node] via accessibility (`ACTION_CLICK`), falling back to its nearest clickable ancestor; false if none succeeds. */
    fun click(node: UiNode): Boolean

    /** Swipes between pixel points in main-screen coordinates; returns once the gesture is over. */
    fun swipe(from: Box, to: Box, durationMs: Long): Boolean

    /** Writes [text] into [target]'s control (`ACTION_SET_TEXT`); false if the target has no editable node. */
    fun type(target: Target, text: String): Boolean

    /** Writes text to the system clipboard. */
    fun setClipboard(text: String): Boolean

    fun back(): Boolean

    /** Blocks until UI events have been quiet for a short window, or [timeoutMs] passes. */
    fun awaitSettle(timeoutMs: Long): Boolean

    fun nowMs(): Long

    /** 调试用：把一行诊断写进实现方决定的位置（默认丢弃）。 */
    fun debugLog(line: String) {}
}

const val CLICK_MAX_ANCESTORS = 4

/**
 * Clicks [node] directly; if that fails, walks up at most [maxAncestors] parents to the nearest
 * clickable ancestor and clicks it once. Any exception is caught and reported as `false`.
 */
fun <N> clickWithAncestorFallback(
    node: N,
    parentOf: (N) -> N?,
    isClickable: (N) -> Boolean,
    performClick: (N) -> Boolean,
    maxAncestors: Int = CLICK_MAX_ANCESTORS,
): Boolean = runCatching {
    if (performClick(node)) return@runCatching true
    var current = parentOf(node)
    repeat(maxAncestors) {
        val ancestor = current ?: return@runCatching false
        if (isClickable(ancestor)) return@runCatching performClick(ancestor)
        current = parentOf(ancestor)
    }
    false

}.getOrDefault(false)
