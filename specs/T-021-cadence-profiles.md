# T-021 节奏重写：三种 profile + UUID 派生

## 目标

替换上一版（指数分布、固定 1800ms、所有动作一视同仁）。按 `ARCHITECTURE.md:146-149` 做三套节奏，参数按安装 UUID 派生。

## 接口（逐字）

```kotlin
package dev.phoneagent.core.run

/** 一台机器上的节奏参数，全部由安装 UUID 派生（同 UUID 同参数）。 */
class CadenceParams(installUuid: String) {
    /** 任务之间：对数正态，均值落在 [60,120]s。 */
    val taskMeanMs: Long
    /** 任务之间：对数正态的 sigma，落在 [0.7,1.2]。 */
    val taskSigma: Double
    /** 会话开始后的首个动作延迟，落在 [0,1800]s。 */
    val phaseMs: Long
    /** 每天最多跑多少条评论，落在 [20,40]。 */
    val dailyCommentCap: Int
}

class Cadence(
    private val params: CadenceParams,
    seed: Long,
    private val sleep: (Long) -> Unit,
) {
    /** 同一任务内两个动作之间：对数正态，均值落在 [800,6000]ms。 */
    fun nextActionDelayMs(): Long
    /** 评论之间：手机端快，均值 1000ms，抖动 ±30%，不设长停。 */
    fun nextCommentDelayMs(): Long
    /** 跑完一条任务到下一条：用 [params.taskMeanMs] 与 [params.taskSigma]。 */
    fun nextTaskDelayMs(): Long
    /** 会话开始前等一次；只该调用一次。 */
    fun waitPhase()
    fun waitAction() = sleep(nextActionDelayMs())
    fun waitComment() = sleep(nextCommentDelayMs())
    fun waitTask() = sleep(nextTaskDelayMs())
}
```

规则：

- **对数正态**：`exp(ln(mean) + sigma·z)`，`z` 取标准正态（Box–Muller），结果夹在 `[100, 10×mean]`。
- 派生：`installUuid` 的 SHA-256 前 16 字节当种子，映射到各区间；**同一个 UUID 多次构造结果一致**。
- 评论节奏**不用对数正态**：`1000 × (0.7 + 0.6·u)`，区间 `[700,1300]`。
- 三者都用 `Random(seed)`，同 seed 同序列。

## Runner 接线

- `Runner` 加 `cadence: Cadence? = null`。
- 动作步骤前 `waitAction()`；`launch` 不等；`submitProof` 前 `waitAction()`。
- 评论步骤（含 `type` 到评论框）由任务包显式选择——**本卡只提供 `waitComment()`，不自动接**，谁用谁调。

## 验收

`./gradlew.bat --offline :core:test --tests '*CadenceTest*'`

1. 同一 `installUuid` 两次构造，`taskMeanMs`/`taskSigma`/`phaseMs`/`dailyCommentCap` 完全一致。
2. 20 个不同 UUID：`taskMeanMs ∈ [60_000,120_000]`、`taskSigma ∈ [0.7,1.2]`、`phaseMs ∈ [0,1_800_000]`、`dailyCommentCap ∈ [20,40]`，且不是同一个值（至少 5 种不同结果）。
3. `nextActionDelayMs()` 取 5000 个：p50 ∈ [0.9×800, 1.2×6000]，**且不是均匀分布**（相邻值差的中位数远小于区间宽度的 1/10）。
4. `nextCommentDelayMs()` 取 1000 个全部在 `[700,1300]`，均值 ∈ `[900,1100]`。
5. 同 seed 两次构造，前 20 个 `nextActionDelayMs` 完全一致。
6. 全量 `:core:test` 不挂（现有 134 条）。

## 禁止

- 不加依赖；不碰 `docs/`、`app/`；**删掉上一版的指数实现与它的断言**（不要两套并存）。
- 不读系统时钟、不直接 `Thread.sleep`（注入）。
- 派生源只用传入的 UUID，不读 OAID / Android ID / 机型。

## 回执

`reports/T-021.md`：退出码、每条用例实际观察值、改动文件。
