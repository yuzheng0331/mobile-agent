package dev.phoneagent.core.quota

/** 任务名里解析出的每种动作目标数；字段含义见 specs/T-005-quota-parser.md。 */
data class Quota(
    val like: Int = 0,
    val favorite: Int = 0,
    val follow: Int = 0,
    val comment: Int = 0,
    val forward: Int = 0,
    /** `共N` 这种合计数：拆不开就不猜，原样放这里 */
    val shared: Int? = null,
    /** `共N` 里提到的动作（如「赞藏评共200」→ 点赞/收藏/评论）：合计值不拆，但"要不要做"要留证据 */
    val sharedActions: Set<String> = emptySet(),
    /** 没看懂的片段，供人工核对 */
    val unknown: List<String> = emptyList(),
)

private enum class Action { LIKE, FAVORITE, FOLLOW, COMMENT, FORWARD }

// 两字别名在前，保证 "点赞"/"关注"/"评论" 等不会先被单字 "赞"/"关"/"评" 截断。
private val aliasTokens = listOf(
    "点赞" to Action.LIKE, "收藏" to Action.FAVORITE, "关注" to Action.FOLLOW,
    "评论" to Action.COMMENT, "转发" to Action.FORWARD,
    "赞" to Action.LIKE, "藏" to Action.FAVORITE, "关" to Action.FOLLOW,
    "评" to Action.COMMENT, "转" to Action.FORWARD,
)

private val actionAlt = aliasTokens.joinToString("|") { it.first }
private val eachOrShared = Regex("((?:$actionAlt)+)(各|共)(\\d+)")
private val numberThenAction = Regex("(\\d+)($actionAlt)")
private val actionThenNumber = Regex("($actionAlt)(\\d+)")
private val leftoverDigits = Regex("\\d+")
private val parens = Regex("[(（][^)）]*[)）]")

private fun tokenizeActions(s: String): List<Action> {
    val result = mutableListOf<Action>()
    var i = 0
    while (i < s.length) {
        val hit = aliasTokens.first { s.startsWith(it.first, i) }
        result += hit.second
        i += hit.first.length
    }
    return result
}

/** 把匹配到的区间原地替换成等长空格，避免后续阶段重新解析同一段文字。 */
private fun blank(buf: StringBuilder, range: IntRange) {
    for (i in range) buf[i] = ' '
}

private fun parseClause(
    clause: String,
    counts: MutableMap<Action, Int>,
    unknown: MutableList<String>,
    sharedActions: MutableSet<Action>,
): Int? {
    val buf = StringBuilder(clause)
    var shared: Int? = null

    for (m in eachOrShared.findAll(clause)) {
        val n = m.groupValues[3].toInt()
        if (m.groupValues[2] == "各") {
            tokenizeActions(m.groupValues[1]).forEach { counts[it] = n }
        } else {
            shared = (shared ?: 0) + n
            sharedActions += tokenizeActions(m.groupValues[1])
        }
        blank(buf, m.range)
    }

    val afterEachShared = buf.toString()
    for (m in numberThenAction.findAll(afterEachShared)) {
        counts[aliasTokens.first { it.first == m.groupValues[2] }.second] = m.groupValues[1].toInt()
        blank(buf, m.range)
    }

    val afterNumberThenAction = buf.toString()
    for (m in actionThenNumber.findAll(afterNumberThenAction)) {
        counts[aliasTokens.first { it.first == m.groupValues[1] }.second] = m.groupValues[2].toInt()
        blank(buf, m.range)
    }

    for (m in leftoverDigits.findAll(buf.toString())) unknown += m.value
    return shared
}

fun parseQuota(name: String): Quota {
    // 关键词之间可能有空格（如「赞 藏 评共200」）：先去掉所有空白，再按逗号切分句。
    val halfWidth = name.map { c -> if (c in '０'..'９') '0' + (c - '０') else c }.joinToString("").filterNot { it.isWhitespace() }
    val noParens = parens.replace(halfWidth, "")

    val counts = mutableMapOf<Action, Int>()
    val unknown = mutableListOf<String>()
    val sharedActions = mutableSetOf<Action>()
    var shared: Int? = null
    for (clause in noParens.split(',', '，')) {
        val clauseShared = parseClause(clause, counts, unknown, sharedActions)
        if (clauseShared != null) shared = (shared ?: 0) + clauseShared
    }

    return Quota(
        like = counts.getOrDefault(Action.LIKE, 0),
        favorite = counts.getOrDefault(Action.FAVORITE, 0),
        follow = counts.getOrDefault(Action.FOLLOW, 0),
        comment = counts.getOrDefault(Action.COMMENT, 0),
        forward = counts.getOrDefault(Action.FORWARD, 0),
        shared = shared,
        sharedActions = sharedActions.map { it.name }.toSet(),
        unknown = unknown,
    )
}
