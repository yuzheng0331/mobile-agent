package dev.phoneagent.core

import dev.phoneagent.core.progress.resolveXhsCommentAccount
import dev.phoneagent.core.progress.xhsCommentAccounts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class XhsCommentAccountsTest {
    private val first = "凤栖\n小红书号 42047785410"
    private val second = "凤栖\n小红书号 222"

    @Test
    fun `snapshot includes legacy and failed entries but deduplicates across tasks and instances`() {
        assertEquals(listOf(first, second), xhsCommentAccounts(linkedMapOf(
            "小红书|$first|t1" to "uploaded",
            "小红书|main|$first|t2" to "uploaded",
            "小红书|clone|$first|t3" to "failed",
            "小红书|clone|$second|t4" to "failed",
            "抖音|main|$second|t5" to "uploaded",
            "小红书|main|旧昵称|t6" to "uploaded",
            "小红书|main|小红书号 333|t7" to "uploaded",
            "invalid" to "uploaded",
        )))
        assertEquals(emptyList(), xhsCommentAccounts(emptyMap()))
    }

    @Test
    fun `legacy nickname upgrades only with one distinct match`() {
        assertEquals(first, resolveXhsCommentAccount("凤栖", listOf(first, first)))
        assertNull(resolveXhsCommentAccount("凤栖", listOf(first, second)))
        assertNull(resolveXhsCommentAccount("不存在", listOf(first)))
        assertNull(resolveXhsCommentAccount("凤栖", emptyList()))
        assertNull(resolveXhsCommentAccount("", listOf(first)))
    }

    @Test
    fun `composite key matches exactly even with duplicate nicknames`() {
        assertEquals(second, resolveXhsCommentAccount(second, listOf(first, second)))
        assertNull(resolveXhsCommentAccount(second, listOf(first)))
    }
}
