package dev.phoneagent.core.progress

/** Only composite account keys can identify a Xiaohongshu comment account. */
fun xhsCommentAccounts(snapshot: Map<String, String>): List<String> =
    normalizeLegacyProgressKeys(snapshot).keys.mapNotNull { key ->
        val parts = key.split('|')
        parts.getOrNull(2)?.takeIf {
            parts.size == 4 && parts[0] == "小红书" && '\n' in it && "小红书号" in it
        }
    }.distinct()

/** Resolve a legacy nickname only when it identifies exactly one known account. */
fun resolveXhsCommentAccount(saved: String, accounts: List<String>): String? =
    if ("小红书号" in saved) saved.takeIf { it in accounts }
    else accounts.distinct().singleOrNull { it.substringBefore('\n') == saved && saved.isNotBlank() }
