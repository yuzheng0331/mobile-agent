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

    fun press(target: Target, long: Boolean): Boolean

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
}
