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
}

/** 整轮编排结果。 */
data class RoundResult(
    val outcomes: List<RoundInstanceOutcome>,
) {
    val failures: List<RoundInstanceOutcome> get() = outcomes.filterNot { it.ok }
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
    execute: (instance: String) -> String?,
): RoundResult {
    val outcomes = mutableListOf<RoundInstanceOutcome>()
    instances.forEachIndexed { index, instance ->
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
