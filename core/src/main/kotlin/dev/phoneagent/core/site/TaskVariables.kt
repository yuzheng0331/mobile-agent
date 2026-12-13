package dev.phoneagent.core.site

import dev.phoneagent.core.quota.Quota
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** 把一条网站任务摊成 pack 能用的变量（T-018）。动作集合只看任务名里出现了哪些动作，不看数量；`forward` 暂不支持，不进 `actions`。 */
/** 口令里通常带一个短链；深链只能用链接本身，不能用整段口令。 */
private fun firstUrl(raw: String?): String =
    raw?.let { Regex("""https?://\S+""").find(it)?.value } ?: ""

fun taskVariables(
    task: Task,
    quota: Quota,
    resolvedAppUrl: String? = null,
    commentAccount: String? = null,
    /** 每次运行都不同：剪贴板内容必须变，否则小红书读过一次就不再弹提示。 */
    stamp: Long = System.currentTimeMillis(),
): Map<String, JsonElement> = mapOf(
    "task" to buildJsonObject {
        put("id", task.id)
        put("stamp", stamp)
        put("name", task.name)
        put("platform", task.platform)
        put("commentAccount", commentAccount ?: "")
        put("linkUrl", task.linkUrl ?: "")
        put("url", firstUrl(task.linkUrl))
        put("appUrl", resolvedAppUrl ?: task.linkUrl?.let { Regex("""xhslink\.(?:cn|com)/o/([A-Za-z0-9]+)""").find(it) }
            ?.let { "xhsdiscover://item/${it.groupValues[1]}" } ?: firstUrl(task.linkUrl))
        put("actions", buildJsonObject {
            put("like", quota.like > 0)
            put("favorite", quota.favorite > 0)
            put("follow", quota.follow > 0)
            put("comment", quota.comment > 0)
        })
    },
)
