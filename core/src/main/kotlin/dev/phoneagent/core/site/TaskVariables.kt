package dev.phoneagent.core.site

import dev.phoneagent.core.quota.Quota
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** 把一条网站任务摊成 pack 能用的变量（T-018）。动作集合只看任务名里出现了哪些动作，不看数量；`forward` 暂不支持，不进 `actions`。 */
/** 口令里通常带一个短链；深链只能用链接本身，不能用整段口令。 */
private fun firstUrl(raw: String?): String =
    raw?.let { Regex("""https?://\S+""").find(it)?.value } ?: ""

private val PER_ACCOUNT_COUNT = Regex("""(?:每个号|每号|(?:一个|1个)号)(?:只|限)?(?:发|评论|评)?(\d+|[一二两三四五六七八九十]+)(?:条|次|评)""")
private val PER_ACCOUNT_ONE = Regex("""(?:一个|1个)号只评(?:论)?(?:一|1)次|(?:限|(?<!\d))(?:1|一)号(?:1|一)评""")

/** 中文数字 → 阿拉伯数字（只支持 1–20：一…十、十一…十九、二十、两）。认不出返回 null。 */
private fun chineseNumeral(raw: String): Int? {
    val digits = mapOf('一' to 1, '二' to 2, '两' to 2, '三' to 3, '四' to 4, '五' to 5, '六' to 6, '七' to 7, '八' to 8, '九' to 9)
    return when {
        raw == "十" -> 10
        raw.length == 1 -> digits[raw[0]]
        raw.length == 2 && raw[0] == '十' -> digits[raw[1]]?.let { 10 + it }
        raw.length == 2 && raw[1] == '十' -> digits[raw[0]]?.let { it * 10 }
        raw.length == 3 && raw[1] == '十' -> {
            val a = digits[raw[0]]; val b = digits[raw[2]]
            if (a != null && b != null) a * 10 + b else null
        }
        else -> null
    }
}

/** 归一全角数字/字母与大小写，并去掉空白，方便从任务描述里识别每号条数规则。 */
private fun normalizeRuleText(raw: String): String = buildString(raw.length) {
    for (c in raw) {
        when {
            c.isWhitespace() -> Unit
            c in '０'..'９' -> append('0' + (c - '０'))
            c in 'Ａ'..'Ｚ' -> append('a' + (c - 'Ａ'))
            c in 'ａ'..'ｚ' -> append('a' + (c - 'ａ'))
            else -> append(c.lowercaseChar())
        }
    }
}

/** 从任务描述里解析"每个号发几条评论"；解析不到返回 null。 */
fun commentsPerAccountFrom(description: String): Int? {
    if (description.isBlank()) return null
    val normalized = normalizeRuleText(description)
    PER_ACCOUNT_COUNT.findAll(normalized)
        .mapNotNull { (it.groupValues[1].toIntOrNull() ?: chineseNumeral(it.groupValues[1]))?.takeIf { n -> n in 1..20 } }
        .firstOrNull()
        ?.let { return it }
    if (PER_ACCOUNT_ONE.containsMatchIn(normalized)) return 1
    return null
}

fun taskVariables(
    task: Task,
    quota: Quota,
    resolvedAppUrl: String? = null,
    commentAccount: String? = null,
    commentsPerAccount: Int = 1,
    /** 每次运行都不同：剪贴板内容必须变，否则小红书读过一次就不再弹提示。 */
    stamp: Long = System.currentTimeMillis(),
): Map<String, JsonElement> {
    val effectiveCommentsPerAccount =
        commentsPerAccountFrom(task.description)
            ?: commentsPerAccountFrom(task.name)
            ?: commentsPerAccount
    return mapOf(
        "task" to buildJsonObject {
            put("id", task.id)
            put("stamp", stamp)
            put("name", task.name)
            put("description", task.description)
            put("platform", task.platform)
            put("commentAccount", commentAccount ?: "")
            put("commentsPerAccount", effectiveCommentsPerAccount)
            put("linkUrl", task.linkUrl ?: "")
            put("url", firstUrl(task.linkUrl))
            put("appUrl", resolvedAppUrl ?: task.linkUrl?.let { Regex("""xhslink\.(?:cn|com)/o/([A-Za-z0-9]+)""").find(it) }
                ?.let { "xhsdiscover://item/${it.groupValues[1]}" } ?: firstUrl(task.linkUrl))
            put("actions", buildJsonObject {
                // 任务名里出现关键字就要做那个动作，数量不参与判断：
                //   关→关注、赞→点赞、藏→收藏、评→评论（「关注/点赞/收藏/评论」自然会命中）
                val n = task.name
                put("like", n.contains("赞") || (task.platform == "微信" && n.contains("👍")))
                put("favorite", n.contains("藏"))
                put("follow", n.contains("关"))
                put("comment", n.contains("评"))
                // 视频号专属「爱心」：任务名里的 ❤/❤️/爱心 → 视频号点赞（只有微信平台认）
                put("heart", task.platform == "微信" && (n.contains("❤") || n.contains("爱心")))
            })
        },
    )
}
