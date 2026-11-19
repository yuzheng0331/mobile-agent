package dev.phoneagent.core

import dev.phoneagent.core.quota.parseQuota
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** 任务名里的数量解析，规则见 specs/T-005-quota-parser.md。 */
class QuotaTest {
    @Test
    fun `各 applies the same count to every listed action in the clause`() {
        val q = parseQuota("赞藏各300,评论100")
        assertEquals(300, q.like)
        assertEquals(300, q.favorite)
        assertEquals(100, q.comment)
        assertEquals(0, q.follow)
        assertEquals(0, q.forward)
        assertNull(q.shared)
    }

    @Test
    fun `number before the action sets just that action's count`() {
        val q = parseQuota("100点赞50关注50评论")
        assertEquals(100, q.like)
        assertEquals(50, q.follow)
        assertEquals(50, q.comment)
        assertEquals(0, q.favorite)
    }

    @Test
    fun `各 works across more than two listed actions`() {
        val q = parseQuota("关赞藏评各100")
        assertEquals(100, q.follow)
        assertEquals(100, q.like)
        assertEquals(100, q.favorite)
        assertEquals(100, q.comment)
    }

    @Test
    fun `共 is kept as a lump sum, not split across the listed actions`() {
        val q = parseQuota("关注150,赞藏共50")
        assertEquals(150, q.follow)
        assertEquals(50, q.shared)
        assertEquals(0, q.like)
        assertEquals(0, q.favorite)
    }

    @Test
    fun `a parenthesised customer code is ignored`() {
        val q = parseQuota("(铭)50关注")
        assertEquals(50, q.follow)
    }

    @Test
    fun `full-width digits are normalised before parsing`() {
        val q = parseQuota("５０关注")
        assertEquals(50, q.follow)
    }
}
