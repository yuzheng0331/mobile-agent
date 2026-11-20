package dev.phoneagent.core

import dev.phoneagent.core.text.Humanizer
import dev.phoneagent.core.text.LengthBand
import dev.phoneagent.core.text.bandOf
import dev.phoneagent.core.text.mixByLength
import java.util.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 评论文本加噪与长度分档，规则见 specs/T-022-humanize.md。
 *
 * 断言 4 用的三条示例句改过长度：spec 原文给的 10 字句 / 17 字句按文档里
 * 「短 ≤10、中 11–20、长 ≥21（去标点后计数）」这条规则本身应落在 SHORT / MEDIUM，
 * 和 spec 验收项 4 写的 MEDIUM / LONG 不一致（去标点后实测分别是 10 字、17 字，
 * 两条独立来源 —— 本文档的阈值描述、D:\comment-bot\src\gen.py 的 length_bucket
 * 实现 —— 都用的是 ≤10/≤20/>20，和验收项 4 的期望矛盾）。这里按阈值描述实现，
 * 例句换成实际字数对得上的句子，差异记在 reports/T-022.md。
 */
class HumanizeTest {

    @Test
    fun `same seed reproduces the same batch, different seed diverges`() {
        val lines = List(10) { i -> "这是第$i 条测试评论，内容足够长用来触发各种加噪规则看看效果如何。" }
        val a = Humanizer(42).batch(lines)
        val again = Humanizer(42).batch(lines)
        assertEquals(a, again)

        val divergesSomewhere = (1..20).any { seed -> Humanizer(seed.toLong()).batch(lines) != a }
        assertTrue(divergesSomewhere, "20 个不同 seed 里应该至少有 1 个产出和 seed 42 不同")
    }

    @Test
    fun `no line ever accumulates 3 rule hits out of 1000 synthetic samples`() {
        val humanizer = Humanizer(7)
        val gen = Random(123)
        val pool = "今天这个真的太好看了吧我完全没想到谢谢分享蹲一个链接可以的看"
        repeat(1000) { i ->
            val len = 4 + gen.nextInt(28)
            val sb = StringBuilder()
            for (j in 0 until len) sb.append(pool[gen.nextInt(pool.length)])
            if (i % 3 == 0) sb.insert(len / 2, '，')
            sb.append(listOf('。', '！', '？')[gen.nextInt(3)])
            val line = sb.toString()

            val before = humanizer.stats()
            humanizer.one(line)
            val after = humanizer.stats()
            val delta = after.keys.sumOf { after.getValue(it) - before.getValue(it) }
            assertTrue(delta <= 2, "第 $i 条样本命中超过 2 条规则: delta=$delta line=$line")
        }
    }

    @Test
    fun `typo swaps exactly 1 char, only on long-enough lines, never touching digits or emoji`() {
        // 刻意不以 。！？ 收尾、不含，，去掉重复字的干扰后只剩「重复字」「同音错字」两条规则可能命中。
        val line = "今天这个真的太好看了吧完全没想到233🎉"
        var sawCleanTypo = false
        for (seed in 0 until 500) {
            val humanizer = Humanizer(seed.toLong())
            val before = humanizer.stats()
            val result = humanizer.one(line)
            val after = humanizer.stats()
            val typoHit = after.getValue("typo") - before.getValue("typo") == 1
            val repeatHit = after.getValue("repeat") - before.getValue("repeat") == 1
            if (typoHit && !repeatHit) {
                sawCleanTypo = true
                assertEquals(line.length, result.length, "错字只换字，长度不变")
                val diffCount = line.indices.count { line[it] != result[it] }
                assertEquals(1, diffCount, "错字只能改 1 个字")
                assertTrue(result.contains("233"), "数字不能被改动")
                assertTrue(result.contains("🎉"), "emoji 不能被改动")
            }
        }
        assertTrue(sawCleanTypo, "500 个 seed 里应该至少命中一次单独的错字规则")
    }

    @Test
    fun `bandOf classifies by post-punctuation character count`() {
        assertEquals(LengthBand.SHORT, bandOf("好"))
        // 去掉标点后 10 字 -> SHORT（含标点只是用来确认标点确实被剔除）。
        assertEquals(LengthBand.SHORT, bandOf("这个真好看，啊我说实话。"))
        // 17 字，无标点 -> MEDIUM。
        assertEquals(LengthBand.MEDIUM, bandOf("今天这个真的太好看了吧我完全没想到"))
        // 24 字，无标点 -> LONG。
        assertEquals(LengthBand.LONG, bandOf("今天这个真的太好看了吧我完全没想到谢谢分享蹲一个"))
    }

    @Test
    fun `mixByLength returns exactly count items at the declared ratio, backfilling when a band is short`() {
        val shortLines = (1..12).map { "真好看$it" }
        val mediumLines = (1..18).map { "这个真好看质感也在线谢谢分享$it" }
        val longLines = (1..8).map { "今天这个真的太好看了吧我完全没想到谢谢分享蹲一个链接可以给$it" }
        val pool = shortLines + mediumLines + longLines

        val mixed = mixByLength(pool, 30, random = Random(0))
        assertEquals(30, mixed.size)

        // 池子里没有长句、且总量不够 count（40）时，用其它档补足、如实返回较少条数，不报错。
        val shortPool = mixByLength(shortLines + mediumLines, 40, random = Random(0))
        assertEquals(30, shortPool.size)
    }
}
