package dev.phoneagent.core.site

/**
 * Pure state for the "new active site tasks" red-dot numeric badge.
 *
 * - [initialized] distinguishes "never established a baseline yet" (first install / fresh login)
 *   from "baseline established when there were 0 active tasks".
 * - [seenIds] records active task IDs already acknowledged by the user (or present at baseline).
 * - [pendingIds] holds currently active task IDs that are not in [seenIds] (`activeIds - seenIds`).
 */
data class TaskBadgeState(
    val initialized: Boolean = false,
    val seenIds: Set<String> = emptySet(),
    val pendingIds: Set<String> = emptySet(),
) {
    val pendingCount: Int
        get() = pendingIds.size
}

/** Extracts unique, non-blank IDs of tasks whose status is `"active"`. */
fun activeTaskIds(tasks: List<Task>): Set<String> =
    tasks.asSequence()
        .filter { it.status == "active" && it.id.isNotBlank() }
        .map { it.id }
        .toSet()

/**
 * Reconciles the latest [activeIds] from the site against [state].
 *
 * On first run ([TaskBadgeState.initialized] == false), all current [activeIds] are recorded as
 * seen and [TaskBadgeState.pendingIds] stays empty so initial install / fresh login does not alert.
 * Afterwards, `pendingIds = activeIds - state.seenIds`, leaving [TaskBadgeState.seenIds] unchanged
 * until the user explicitly opens/acknowledges the badge via [markTasksRead].
 */
fun reconcileActiveTasks(state: TaskBadgeState, activeIds: Set<String>): TaskBadgeState {
    if (!state.initialized) {
        return TaskBadgeState(
            initialized = true,
            seenIds = activeIds,
            pendingIds = emptySet(),
        )
    }
    return state.copy(pendingIds = activeIds - state.seenIds)
}

/**
 * Marks all pending (and any supplied [activeIds]) tasks as seen and clears the badge count to 0.
 */
fun markTasksRead(state: TaskBadgeState, activeIds: Set<String> = emptySet()): TaskBadgeState =
    TaskBadgeState(
        initialized = true,
        seenIds = state.seenIds + state.pendingIds + activeIds,
        pendingIds = emptySet(),
    )

/** Returns an uninitialized empty state (used on logout or switching accounts). */
fun resetTaskBadge(): TaskBadgeState = TaskBadgeState()
