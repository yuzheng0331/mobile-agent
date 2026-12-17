package dev.phoneagent.core.run

import dev.phoneagent.core.progress.normalizeLegacyProgressKeys

/** 矩阵里的单个号位状态：[instance] 为实例标识，[account] 为展示账号/槽位名，[done] 表示已 uploaded。 */
data class ProgressRow(
    val instance: String,
    val account: String,
    val done: Boolean,
)

/**
 * 从 [dev.phoneagent.core.progress.Progress.snapshot] 中提取所有 `"uploaded"` 记录，
 * 转为 `(taskId, instance, account)` 三元组（自动归一化旧 3 段键，去重并保留首次出现顺序）。
 */
fun uploadedProgressEntries(snapshot: Map<String, String>): List<Triple<String, String, String>> {
    if (snapshot.isEmpty()) return emptyList()
    val normalized = normalizeLegacyProgressKeys(snapshot)
    val result = LinkedHashSet<Triple<String, String, String>>()
    for ((rawKey, state) in normalized) {
        if (state != "uploaded") continue
        val parts = rawKey.split('|')
        if (parts.size != 4) continue
        val instance = parts[1].trim()
        val account = parts[2].trim()
        val taskId = parts[3].trim()
        if (instance.isEmpty() || account.isEmpty() || taskId.isEmpty()) continue
        result += Triple(taskId, instance, account)
    }
    return result.toList()
}

/**
 * 将站点任务列表与本地已完成进度渲染为「任务 × 号位」矩阵文本：
 * - [tasks] 为 `(taskId, name)`，按站点返回顺序（`created_at desc`）排列；
 * - [entries] 为 `(task, instance, account)` 三元组（已 `uploaded` 条目）；
 * - [slots] 为当前 `carrierSlots` 解析出的承载槽位列表。
 *
 * 规则：
 * - 本体/分身段：进度表里出现过的全部 `main`/`clone` 账号（`main` 在前、`clone` 在后）；
 * - 承载槽位段：[slots] 对应的槽位（按 [carrierSlotLabel] 展示），位于本体段之后；
 * - 任务名优先取站点列表，查不到或为空时取任务 id 前 8 位。
 */
fun progressMatrix(
    tasks: List<Pair<String, String>>,
    entries: List<Triple<String, String, String>>,
    slots: List<CarrierSlot>,
): String {
    val taskNameById = LinkedHashMap<String, String>()
    val orderedTaskIds = LinkedHashSet<String>()
    for ((rawId, rawName) in tasks) {
        val taskId = rawId.trim()
        if (taskId.isEmpty()) continue
        orderedTaskIds += taskId
        taskNameById.putIfAbsent(taskId, rawName.trim())
    }
    for ((rawTask, _, _) in entries) {
        val taskId = rawTask.trim()
        if (taskId.isNotEmpty()) {
            orderedTaskIds += taskId
        }
    }
    if (orderedTaskIds.isEmpty()) return "暂无进度"

    val uniqueSlots = LinkedHashMap<String, CarrierSlot>()
    for (slot in slots) {
        val kind = slot.kind.trim()
        val pkg = slot.pkg.trim()
        if (kind.isEmpty() || pkg.isEmpty()) continue
        val inst = carrierInstance(slot)
        uniqueSlots.putIfAbsent(inst, slot)
    }

    val expectedMainAccountsSet = LinkedHashSet<Pair<String, String>>()
    val doneMainKeys = HashSet<Triple<String, String, String>>()
    val doneSlotKeys = HashSet<Pair<String, String>>()
    for ((rawTask, rawInstance, rawAccount) in entries) {
        val taskId = rawTask.trim()
        val instance = rawInstance.trim()
        val account = rawAccount.trim()
        if (taskId.isEmpty() || instance.isEmpty()) continue
        doneSlotKeys += (taskId to instance)
        if ((instance == "main" || instance == "clone") && account.isNotEmpty()) {
            expectedMainAccountsSet += (instance to account)
            doneMainKeys += Triple(taskId, instance, account)
        }
    }

    val expectedMainAccounts = expectedMainAccountsSet.sortedWith(
        compareBy<Pair<String, String>>({ if (it.first == "main") 0 else 1 }, { it.second }),
    )

    val blocks = orderedTaskIds.map { taskId ->
        val escapedTask = escapeMatrixField(taskId)
        val mainRows = expectedMainAccounts.map { (instance, account) ->
            val done = Triple(taskId, instance, account) in doneMainKeys ||
                Triple(escapedTask, instance, escapeMatrixField(account)) in doneMainKeys
            ProgressRow(instance = instance, account = account, done = done)
        }
        val slotRows = uniqueSlots.entries.map { (inst, slot) ->
            val done = (taskId to inst) in doneSlotKeys ||
                (escapedTask to escapeMatrixField(inst)) in doneSlotKeys
            ProgressRow(instance = inst, account = carrierSlotLabel(slot), done = done)
        }

        val doneCount = mainRows.count { it.done } + slotRows.count { it.done }
        val totalCount = mainRows.size + slotRows.size
        val title = taskNameById[taskId]?.takeIf { it.isNotEmpty() } ?: taskId.take(8)

        buildList {
            add("$title  $doneCount/$totalCount")
            if (mainRows.isNotEmpty()) {
                val rendered = mainRows.joinToString("   ") { row ->
                    "${row.instance}·${row.account} ${if (row.done) "✅" else "⬜"}"
                }
                add("  本体/分身  $rendered")
            }
            if (slotRows.isNotEmpty()) {
                val rendered = slotRows.joinToString("   ") { row ->
                    "${row.account} ${if (row.done) "✅" else "⬜"}"
                }
                add("  承载槽位   $rendered")
            }
        }.joinToString("\n")
    }

    return blocks.joinToString("\n\n")
}

private fun escapeMatrixField(value: String): String =
    value.replace("|", "_").replace("·", "_")
