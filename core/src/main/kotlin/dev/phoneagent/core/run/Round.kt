package dev.phoneagent.core.run

import dev.phoneagent.core.progress.Progress
import dev.phoneagent.core.progress.normalizeLegacyProgressKeys

/** 一轮要执行的实例序列：本体永远在前（项目所有者的决定）。 */
fun roundPlan(includeClone: Boolean): List<String> =
    if (includeClone) listOf("main", "clone") else listOf("main")

/**
 * 解析容器分身名列表：支持英文逗号 `,`、中文逗号 `，`、顿号 `、` 及任意空白分隔，
 * 去除空白项与重复项，保留首次出现顺序。
 */
fun parseContainerClones(text: String): List<String> {
    if (text.isBlank()) return emptyList()
    val seen = LinkedHashSet<String>()
    val current = StringBuilder()
    for (ch in text) {
        if (ch == ',' || ch == '，' || ch == '、' || ch.isWhitespace()) {
            if (current.isNotEmpty()) {
                seen += current.toString()
                current.setLength(0)
            }
        } else {
            current.append(ch)
        }
    }
    if (current.isNotEmpty()) seen += current.toString()
    return seen.toList()
}

/**
 * 为容器内的每个分身生成独立实例标识 `container:<pkg>#<clone>`，
 * 用于 `task.inst` 和进度键的 `instance` 段隔离；去空、去重、保序。
 */
fun containerInstances(pkg: String, clones: List<String>): List<String> {
    val cleanPkg = pkg.trim()
    if (cleanPkg.isEmpty()) return emptyList()
    return clones.asSequence()
        .map(String::trim)
        .filter(String::isNotEmpty)
        .distinct()
        .map { clone -> "container:$cleanPkg#$clone" }
        .toList()
}

/**
 * 格式化容器多开一轮的逐条结果：
 * `容器：0-小红书 ✅、1-小红书 ❌（原因）`
 */
fun containerRoundSummary(result: RoundResult): String {
    if (result.outcomes.isEmpty()) return "容器：无分身可执行"
    val items = result.outcomes.joinToString("、") { outcome ->
        val label = outcome.instance.substringAfter('#', outcome.instance)
        if (outcome.ok) "$label ✅" else "$label ❌（${outcome.error}）"
    }
    return "容器：$items"
}

/** 分身槽位定义：承载类型（`container` / `standalone`）、包名、容器内分身名（独立安装为空）。 */
data class CarrierSlot(
    val kind: String,
    val pkg: String,
    val clone: String = "",
)

/**
 * 解析多行分身槽位配置（每行 `kind|pkg|clone`）：
 * - 跳过空行与缺少类型/包名的无效行；
 * - `clone` 可为空（支持 `standalone|pkg|` 与 `standalone|pkg`）；
 * - 去重并保留首次出现顺序。
 */
fun parseCarrierSlots(text: String): List<CarrierSlot> {
    if (text.isBlank()) return emptyList()
    val seen = LinkedHashMap<String, CarrierSlot>()
    for (rawLine in text.lineSequence()) {
        val line = rawLine.trim()
        if (line.isEmpty()) continue
        val parts = line.split('|', limit = 3)
        if (parts.size < 2) continue
        val kind = parts[0].trim()
        val pkg = parts[1].trim()
        val clone = parts.getOrElse(2) { "" }.trim()
        if (kind.isEmpty() || pkg.isEmpty()) continue
        val slot = CarrierSlot(kind = kind, pkg = pkg, clone = clone)
        seen.putIfAbsent(carrierInstance(slot), slot)
    }
    return seen.values.toList()
}

/**
 * 生成分身槽位实例串，用于 `task.inst` 与进度键的 `instance` 段隔离：
 * `<kind>:<pkg>`（clone 为空）或 `<kind>:<pkg>#<clone>`（clone 非空）。
 */
fun carrierInstance(slot: CarrierSlot): String {
    val kind = slot.kind.trim()
    val pkg = slot.pkg.trim()
    val clone = slot.clone.trim()
    return if (clone.isEmpty()) "$kind:$pkg" else "$kind:$pkg#$clone"
}

/** 承载包名简写：已知承载返回中文短名，未知原样返回。 */
fun carrierLabel(pkg: String): String = when (val clean = pkg.trim()) {
    "info.red.virtual" -> "悟空"
    "com.xmei.xiyoufs" -> "西游"
    "dkplugin.mnq.nmk" -> "小X独立"
    else -> clean
}

/** 单个槽位的展示名：有分身名时为 `<简写>#<分身名>`，否则为 `<简写>`。 */
fun carrierSlotLabel(slot: CarrierSlot): String {
    val name = carrierLabel(slot.pkg)
    val clone = slot.clone.trim()
    return if (clone.isEmpty()) name else "$name#$clone"
}

/**
 * 格式化分身槽位一轮的逐条结果：
 * `槽位：悟空#0-小红书 ✅、悟空#1-小红书 ✅、西游#0-小红书 ❌（未登录）`
 */
fun carrierRoundSummary(result: RoundResult): String {
    if (result.outcomes.isEmpty()) return "槽位：无槽位可执行"
    val items = result.outcomes.joinToString("、") { outcome ->
        val body = outcome.instance.substringAfter(':', outcome.instance)
        val pkg = body.substringBefore('#')
        val clone = body.substringAfter('#', "")
        val label = if (clone.isBlank()) carrierLabel(pkg) else "${carrierLabel(pkg)}#$clone"
        if (outcome.ok) "$label ✅" else "$label ❌（${outcome.error}）"
    }
    return "槽位：$items"
}

/**
 * 从进度表按实例计数本次任务的完成账号数（只认 `"uploaded"`），返回状态栏汇总行：
 * `本轮：本体 x 个号完成，分身 y 个号完成`。
 */
fun roundSummary(progress: Progress, taskId: String, platform: String): String {
    val wantPlatform = escapeField(platform)
    val wantTask = escapeField(taskId)
    val entries = normalizeLegacyProgressKeys(progress.snapshot())
    var mainCount = 0
    var cloneCount = 0
    for ((rawKey, state) in entries) {
        if (state != "uploaded") continue
        val parts = rawKey.split('|')
        if (parts.size != 4) continue
        if (parts[0] != wantPlatform || parts[3] != wantTask || parts[2].isBlank()) continue
        when (parts[1]) {
            "main" -> mainCount++
            "clone" -> cloneCount++
        }
    }
    return "本轮：本体 $mainCount 个号完成，分身 $cloneCount 个号完成"
}

private fun escapeField(value: String): String =
    value.replace("|", "_").replace("·", "_")

/** 单实例在整轮中的结果：[error] 为空表示成功，非空为失败原因。 */
data class RoundInstanceOutcome(
    val instance: String,
    val error: String? = null,
) {
    val ok: Boolean get() = error == null
    val skipped: Boolean get() = error?.startsWith(CLONE_SKIPPED) == true
}

/** 整轮编排结果。 */
data class RoundResult(
    val outcomes: List<RoundInstanceOutcome>,
) {
    val failures: List<RoundInstanceOutcome> get() = outcomes.filter { !it.ok && !it.skipped }
    val skipped: List<RoundInstanceOutcome> get() = outcomes.filter { it.skipped }
    val allOk: Boolean get() = failures.isEmpty()
}

/**
 * 按 [instances] 顺序逐个执行 [execute]：
 * - 仅在相邻两个实例之间调用 [resetBetween] 做状态复位；
 * - 单个实例返回失败原因或抛出异常时记录失败、不中断后续实例。
 *
 * [execute] 返回失败原因；返回 `null` 表示该实例成功。
 */
fun runRound(
    instances: List<String>,
    resetBetween: () -> Unit = {},
    stop: () -> Boolean = { false },
    execute: (instance: String) -> String?,
): RoundResult {
    val outcomes = mutableListOf<RoundInstanceOutcome>()
    for ((index, instance) in instances.withIndex()) {
        if (stop()) break
        if (index > 0) {
            runCatching { resetBetween() }
        }
        val error = try {
            execute(instance)
        } catch (e: Exception) {
            e.message ?: e::class.simpleName ?: "运行出错"
        }
        outcomes += RoundInstanceOutcome(instance, error)
    }
    return RoundResult(outcomes)
}

/** 抖音任务名是否包含至少一项互动要求关键字（关/赞/藏/评）。 */
fun hasDouyinAction(taskName: String): Boolean =
    taskName.contains('关') || taskName.contains('赞') || taskName.contains('藏') || taskName.contains('评')

/** 单条抖音任务批跑状态。 */
enum class DouyinTaskStatus { DONE, SKIPPED, FAILED }

/** 单条抖音任务在批跑中的结果。 */
data class DouyinTaskOutcome(
    val name: String,
    val status: DouyinTaskStatus,
    val detail: String? = null,
)

private fun douyinTaskLabel(name: String, maxChars: Int = 16): String {
    val clean = name.trim()
    return if (clean.length <= maxChars) clean else clean.take(maxChars - 1) + "…"
}

/**
 * 格式化「跑所有抖音任务（逐条）」结束汇总：
 * ```
 * 抖音任务：2 条
 *   (铭)30评论④限1号1评  ✅ 完成
 *   ①洛阳偃师万…  ❌ 第 7 步（打开评论面板）
 * ```
 */
fun douyinBatchSummary(outcomes: List<DouyinTaskOutcome>): String {
    val header = "抖音任务：${outcomes.size} 条"
    if (outcomes.isEmpty()) return header
    val rows = outcomes.map { item ->
        val label = douyinTaskLabel(item.name)
        when (item.status) {
            DouyinTaskStatus.DONE -> "  $label  ✅ 完成"
            DouyinTaskStatus.SKIPPED -> "  $label  ⏭ 跳过（${item.detail ?: "没有互动要求"}）"
            DouyinTaskStatus.FAILED -> "  $label  ❌ ${item.detail ?: "运行失败"}"
        }
    }
    return (listOf(header) + rows).joinToString("\n")
}

/** 单条微信视频号任务在批跑中的结果。 */
data class WechatTaskOutcome(
    val name: String,
    val roundSummary: String,
    val failureLines: List<String> = emptyList(),
) {
    val ok: Boolean get() = failureLines.isEmpty()
}

/**
 * 格式化「跑所有微信视频号任务」结束汇总：
 * ```
 * 微信视频号任务：2 条（实例：本体+分身）
 *   任务A  ✅ 本轮：本体 3 个号完成，分身 2 个号完成
 *   任务B  ❌ 本轮：本体 2 个号完成，分身 0 个号完成（分身 失败：相册里最新的三张都不是二维码）
 * ```
 */
fun wechatBatchSummary(outcomes: List<WechatTaskOutcome>, includeClone: Boolean): String {
    val mode = if (includeClone) "本体+分身" else "仅本体"
    val header = "微信视频号任务：${outcomes.size} 条（实例：$mode）"
    if (outcomes.isEmpty()) return header
    val rows = outcomes.map { item ->
        val label = douyinTaskLabel(item.name)
        if (item.ok) {
            "  $label  ✅ ${item.roundSummary}"
        } else {
            val detail = item.failureLines.joinToString("；")
            val summaryPart = if (item.roundSummary.isBlank()) detail else "${item.roundSummary}（$detail）"
            "  $label  ❌ $summaryPart"
        }
    }
    return (listOf(header) + rows).joinToString("\n")
}
