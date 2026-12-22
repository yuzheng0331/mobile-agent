package dev.phoneagent.core.run

import dev.phoneagent.core.progress.normalizeLegacyProgressKeys

/** 矩阵里的单个号位状态：[instance] 为实例标识，[account] 为展示账号/槽位名，[done] 表示已 uploaded。 */
data class ProgressRow(
    val instance: String,
    val account: String,
    val done: Boolean,
)

/** Shared statistics for the card view and the compatible text report. */
data class ProgressTaskBlock(
    val taskId: String,
    val title: String,
    val doneCount: Int,
    val totalCount: Int,
    val mainRows: List<ProgressRow>,
    val slotRows: List<ProgressRow>,
    val platform: String = "",
    val unmatchedSubmissions: Int = 0,
)

@kotlinx.serialization.Serializable
data class ProgressTaskInfo(val id: String, val name: String, val platform: String)

/** Retain historical names, including tasks no longer returned by the site. */
fun mergeProgressTaskInfo(cached: List<ProgressTaskInfo>, fetched: List<ProgressTaskInfo>): List<ProgressTaskInfo> {
    val merged = cached.associateByTo(linkedMapOf()) { it.id }
    for (task in fetched) {
        if (task.id.isBlank()) continue
        val old = merged[task.id]
        merged[task.id] = task.copy(
            name = task.name.takeIf { it.isNotBlank() } ?: old?.name.orEmpty(),
            platform = task.platform.takeIf { it.isNotBlank() } ?: old?.platform.orEmpty(),
        )
    }
    return merged.values.toList()
}

/** Card-only projection; the compatible text report below keeps its original rules. */
fun progressCardBlocks(
    tasks: List<ProgressTaskInfo>,
    snapshot: Map<String, String>,
    slots: List<CarrierSlot>,
    cached: List<ProgressTaskInfo> = emptyList(),
    unmatchedSubmissions: Map<String, Int> = emptyMap(),
): List<ProgressTaskBlock> {
    val unmatched = unmatchedSubmissions.entries.groupBy { it.key.trim().lowercase(java.util.Locale.ROOT) }
        .mapValues { (_, entries) -> entries.sumOf { it.value.coerceAtLeast(0) } }
    val metadata = mergeProgressTaskInfo(
        cached.map { it.copy(id = it.id.trim()) }, tasks.map { it.copy(id = it.id.trim()) },
    ).associateBy { it.id }
    val normalized = normalizeLegacyProgressKeys(snapshot)
    val keys = normalized.keys.map { it.split('|') }.filter {
        it.size == 4 && it.all(String::isNotBlank)
    }
    val uploaded = uploadedProgressEntries(normalized)
    val ids = linkedSetOf<String>()
    tasks.mapTo(ids) { it.id.trim() }
    uploaded.mapTo(ids) { it.first }
    unmatched.filterValues { it > 0 }.keys.filterTo(ids) { id -> ids.none { it.trim().equals(id, ignoreCase = true) } }
    return ids.filter { it.isNotBlank() }.map { id ->
        val info = metadata[id]
        val inferred = keys.filter { it[3] == id }.map { it[0] }.distinct().singleOrNull().orEmpty()
        val platform = info?.platform?.takeIf { it.isNotBlank() } ?: inferred
        // Unknown/ambiguous platforms cannot safely borrow another task's accounts.
        val scoped = normalized.filterKeys { key ->
            val parts = key.split('|')
            parts.size == 4 && platform.isNotEmpty() && parts[0] == platform &&
                !looksLikeSiteUserId(parts[2])
        }
        progressTaskBlocks(
            listOf(id to info?.name.orEmpty()), uploadedProgressEntries(scoped),
            if (platform == "小红书") slots else emptyList(),
        ).first { it.taskId == id }.copy(
            platform = platform,
            unmatchedSubmissions = unmatched[id.trim().lowercase(java.util.Locale.ROOT)] ?: 0,
        )
    }
}

private val SITE_USER_ID = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")

/** 旧进度里把站点用户 id 当账号名的脏数据；只在卡片投影里过滤，不改原进度。 */
fun looksLikeSiteUserId(account: String): Boolean = SITE_USER_ID.matches(account.trim())

fun progressAccountLabel(platform: String, row: ProgressRow): String = when {
    platform == "抖音" || platform == "微信" -> row.account
    platform == "小红书" && row.instance == "main" -> "本体·${row.account}"
    platform == "小红书" && row.instance == "clone" -> "系统分身·${row.account}"
    else -> "${row.instance}·${row.account}"
}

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
 * 将站点任务列表与本地已完成进度统计为「任务 × 号位」结构：
 * - [tasks] 为 `(taskId, name)`，按站点返回顺序（`created_at desc`）排列；
 * - [entries] 为 `(task, instance, account)` 三元组（已 `uploaded` 条目）；
 * - [slots] 为当前 `carrierSlots` 解析出的承载槽位列表。
 *
 * 规则：
 * - 本体/分身段：进度表里出现过的全部 `main`/`clone` 账号（`main` 在前、`clone` 在后）；
 * - 承载槽位段：[slots] 对应的槽位（按 [carrierSlotLabel] 展示），位于本体段之后；
 * - 任务名优先取站点列表，查不到或为空时取任务 id 前 8 位。
 */
fun progressTaskBlocks(
    tasks: List<Pair<String, String>>,
    entries: List<Triple<String, String, String>>,
    slots: List<CarrierSlot>,
): List<ProgressTaskBlock> {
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
    if (orderedTaskIds.isEmpty()) return emptyList()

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

    return orderedTaskIds.map { taskId ->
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

        ProgressTaskBlock(taskId, title, doneCount, totalCount, mainRows, slotRows)
    }
}

/** Keeps the original report format for existing callers. */
fun progressMatrix(
    tasks: List<Pair<String, String>>,
    entries: List<Triple<String, String, String>>,
    slots: List<CarrierSlot>,
): String {
    val blocks = progressTaskBlocks(tasks, entries, slots)
    if (blocks.isEmpty()) return "暂无进度"
    return blocks.joinToString("\n\n") { block ->
        val (_, title, doneCount, totalCount, mainRows, slotRows) = block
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
}

private fun escapeMatrixField(value: String): String =
    value.replace("|", "_").replace("·", "_")
