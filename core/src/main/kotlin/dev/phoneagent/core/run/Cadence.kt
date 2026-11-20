package dev.phoneagent.core.run

import java.security.MessageDigest
import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * 一台机器上的节奏参数，全部由安装 UUID 派生（同 UUID 同参数，T-021）：
 * SHA-256 前 16 字节切成 4 段 4 字节，各自归一化到 [0,1] 再线性映射到自己的区间。
 * 派生源只取 [installUuid]：不读 OAID / Android ID / 机型。
 */
class CadenceParams(installUuid: String) {
    /** 任务之间：对数正态，均值落在 [1000,3000]ms（比人快，用户要求）。 */
    val taskMeanMs: Long
    /** 任务之间：对数正态的 sigma，落在 [0.3,0.7]。 */
    val taskSigma: Double
    /** 会话开始后的首个动作延迟，落在 [0,5000]ms。 */
    val phaseMs: Long
    /** 同一任务内动作之间的均值，落在 [300,900]ms。 */
    val actionMeanMs: Long

    init {
        val hash = MessageDigest.getInstance("SHA-256").digest(installUuid.toByteArray())
        // 4 字节一段 → [0,1]；0xFFFFFFFF 段落到 1.0，全零段落到 0.0。
        fun unit(chunk: Int): Double {
            var bits = 0L
            for (i in 0 until 4) bits = (bits shl 8) or (hash[chunk * 4 + i].toLong() and 0xFF)
            return bits.toDouble() / 0xFFFFFFFFL.toDouble()
        }
        taskMeanMs = (1_000 + unit(0) * 2_000).toLong()
        taskSigma = 0.3 + unit(1) * 0.4
        phaseMs = (unit(2) * 5_000).toLong()
        actionMeanMs = (300 + unit(4) * 600).toLong()
    }
}

/**
 * 动作间的等待（T-021，替换上一版指数分布）。三种节奏共用同一个 [Random]：同 seed 同序列。
 * [sleep] 注入：测试里记账，真机上传给 Thread.sleep；本类不读系统时钟。
 */
class Cadence(
    private val params: CadenceParams,
    seed: Long,
    private val sleep: (Long) -> Unit,
) {
    private val random = Random(seed)

    /** 同一任务内两个动作之间：对数正态，均值落在 [800,6000]ms。 */
    fun nextActionDelayMs(): Long = logNormal(params.actionMeanMs.toDouble(), ACTION_SIGMA)

    /** 评论之间：均值 300ms，抖动 ±30%，不设长停（用户要求比人快）。 */
    fun nextCommentDelayMs(): Long = (300 * (0.7 + 0.6 * random.nextDouble())).toLong()

    /** 跑完一条任务到下一条：用 [CadenceParams.taskMeanMs] 与 [CadenceParams.taskSigma]。 */
    fun nextTaskDelayMs(): Long = logNormal(params.taskMeanMs.toDouble(), params.taskSigma)

    /** 会话开始前等一次；只该调用一次。 */
    fun waitPhase() = sleep(params.phaseMs)

    fun waitAction() = sleep(nextActionDelayMs())
    fun waitComment() = sleep(nextCommentDelayMs())
    fun waitTask() = sleep(nextTaskDelayMs())

    /** exp(ln(mean) + sigma·z)，z 取标准正态（Box–Muller），结果夹在 [100, 10×mean]。 */
    private fun logNormal(mean: Double, sigma: Double): Long {
        val u1 = random.nextDouble().let { if (it <= 0.0) Double.MIN_VALUE else it }
        val u2 = random.nextDouble()
        val z = sqrt(-2 * ln(u1)) * cos(2 * PI * u2)
        val raw = exp(ln(mean) + sigma * z)
        return raw.toLong().coerceIn(100L, (10 * mean).toLong())
    }

    private companion object {
            const val ACTION_SIGMA = 0.5
    }
}
