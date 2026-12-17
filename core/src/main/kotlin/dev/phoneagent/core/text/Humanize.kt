package dev.phoneagent.core.text

import java.util.Random

/** 一条评论的噪声规则统计，便于观察命中情况。 */
data class HumanizeStats(val typo: Int, val repeat: Int, val punct: Int, val split: Int, val drop: Int, val kaomoji: Int)

/** 长度分档：短 ≤10 字、中 11–20、长 ≥21（去标点后计数）。 */
enum class LengthBand { SHORT, MEDIUM, LONG }

private val PUNCT_REGEX = Regex("[\\s，。！？、；：“”‘’（）()《》【】\\[\\]{}—…·~～,.!?;:\"'-]")

private fun stripPunct(line: String): String = PUNCT_REGEX.replace(line, "")

fun bandOf(line: String): LengthBand {
    val n = stripPunct(line).length
    return when {
        n <= 10 -> LengthBand.SHORT
        n <= 20 -> LengthBand.MEDIUM
        else -> LengthBand.LONG
    }
}

private fun isHanzi(c: Char): Boolean = c.code in 0x4E00..0x9FFF

private val KAOMOJI = listOf("(๑•̀ㅂ•́)و✧", "(｡･ω･｡)", "orz", "233", "awa", "QAQ")

// 同音错字表：的/得、在/再、那/哪、看/刊、买/卖、是/事（双向）。
private val HOMOPHONES: Map<Char, Char> = mapOf(
    '的' to '得', '得' to '的',
    '在' to '再', '再' to '在',
    '那' to '哪', '哪' to '那',
    '看' to '刊', '刊' to '看',
    '买' to '卖', '卖' to '买',
    '是' to '事', '事' to '是',
)

private val SENTENCE_END = setOf('。', '！', '？')

/**
 * 评论文本加噪：规则见 specs/T-022-humanize.md，顺序固定、每条最多命中 2 条规则。
 * 全部随机数来自构造时传入的 seed，同 seed 同输出。
 */
class Humanizer(seed: Long) {
    private val rnd = Random(seed)
    private var typo = 0
    private var repeat = 0
    private var punct = 0
    private var split = 0
    private var drop = 0
    private var kaomoji = 0

    /** 单句加噪：每条最多命中 2 条规则；返回结果与统计（统计累加到内部计数）。 */
    fun one(line: String): String {
        var text = line
        var hits = 0

        // 颜文字：去标点后 ≤10 字，30%，句尾追加固定表里的一个（短评论最容易看到的痕迹）。
        if (hits < 2 && stripPunct(text).length <= 10 && rnd.nextDouble() < 0.30) {
            text += KAOMOJI[rnd.nextInt(KAOMOJI.size)]
            kaomoji++
            hits++
        }

        // 缺标点：句末有 。！？，25%，去掉一个。
        if (hits < 2 && text.isNotEmpty() && text.last() in SENTENCE_END && rnd.nextDouble() < 0.25) {
            text = text.dropLast(1)
            drop++
            hits++
        }

        // 多标点：句末是 。！？，8%，重复成 。。/！！/？？ 或加 ……。
        if (hits < 2 && text.isNotEmpty() && text.last() in SENTENCE_END && rnd.nextDouble() < 0.08) {
            text = if (rnd.nextBoolean()) text + text.last() else text + "……"
            punct++
            hits++
        }

        // 断句：句中有，，10%，第一个逗号换成换行。
        if (hits < 2 && text.contains('，') && rnd.nextDouble() < 0.10) {
            val idx = text.indexOf('，')
            text = text.substring(0, idx) + "\n" + text.substring(idx + 1)
            split++
            hits++
        }

        // 重复字：句长 ≥6，5%，随机一个汉字重复一次。
        if (hits < 2 && text.length >= 6 && rnd.nextDouble() < 0.05) {
            val hanziIdx = text.indices.filter { isHanzi(text[it]) }
            if (hanziIdx.isNotEmpty()) {
                val pick = hanziIdx[rnd.nextInt(hanziIdx.size)]
                text = text.substring(0, pick + 1) + text[pick] + text.substring(pick + 1)
                repeat++
                hits++
            }
        }

        // 同音错字：去标点后 ≥8 字，10%，只用固定表换 1 个字。
        if (hits < 2 && stripPunct(text).length >= 8 && rnd.nextDouble() < 0.10) {
            val candidates = text.indices.filter { HOMOPHONES.containsKey(text[it]) }
            if (candidates.isNotEmpty()) {
                val pick = candidates[rnd.nextInt(candidates.size)]
                val replacement = HOMOPHONES.getValue(text[pick])
                text = text.substring(0, pick) + replacement + text.substring(pick + 1)
                typo++
                hits++
            }
        }

        return text
    }

    /** 整批加噪，返回同样顺序的结果。 */
    fun batch(lines: List<String>): List<String> = lines.map { one(it) }

    /** 累计命中统计，键是规则名（typo/repeat/punct/split/drop/kaomoji）。 */
    fun stats(): Map<String, Int> = mapOf(
        "typo" to typo,
        "repeat" to repeat,
        "punct" to punct,
        "split" to split,
        "drop" to drop,
        "kaomoji" to kaomoji,
    )
}

/** 按 3:5:2 取样；不够的档用其它档补足，总数等于 [count]（池子不够时如实返回较少条数）。 */
fun mixByLength(
    lines: List<String>,
    count: Int,
    weights: List<Int> = listOf(3, 5, 2),
    random: Random = Random(0),
): List<String> {
    require(weights.size == 3) { "weights 需要 短:中:长 三个数" }
    val totalW = weights.sum()
    val tShort = Math.round(count * weights[0].toDouble() / totalW).toInt()
    val tMedium = Math.round(count * weights[1].toDouble() / totalW).toInt()
    val tLong = (count - tShort - tMedium).coerceAtLeast(0)
    val targets = mapOf(LengthBand.SHORT to tShort, LengthBand.MEDIUM to tMedium, LengthBand.LONG to tLong)

    val byBand = LengthBand.values().associateWith { band ->
        lines.filter { bandOf(it) == band }.toMutableList().also { java.util.Collections.shuffle(it, random) }
    }

    val picked = mutableListOf<String>()
    val leftovers = mutableListOf<String>()
    for (band in LengthBand.values()) {
        val pool = byBand.getValue(band)
        val take = targets.getValue(band).coerceIn(0, pool.size)
        picked += pool.take(take)
        leftovers += pool.drop(take)
    }

    val stillNeeded = count - picked.size
    if (stillNeeded > 0) picked += leftovers.take(stillNeeded)
    return picked
}
