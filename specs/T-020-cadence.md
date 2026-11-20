# T-020 节奏（Cadence）

## 目标

让相邻动作之间不像机器：间隔按指数分布，偶尔长停，全部由 seed 决定、可复现。参考 `D:\comment-bot\src\send.js:58,289,300`。

## 接口（逐字）

```kotlin
package dev.phoneagent.core.run

/**
 * 动作之间的等待。所有随机数来自 [seed]，同 seed 同序列。
 * [sleep] 注入，测试里记账、真机上传给 Thread.sleep。
 */
class Cadence(
    seed: Long,
    private val sleep: (Long) -> Unit,
    val meanMs: Long = 1800,
    val longChance: Double = 0.05,
    val longMs: Long = 12_000,
) {
    /** 下一个动作前的等待时长（毫秒）：指数分布，5% 概率换成一次长停。 */
    fun nextDelayMs(): Long

    /** 等一次：调 [nextDelayMs] 再交给 [sleep]。 */
    fun waitBeforeAction()
}
```

规则：

- 指数分布：`-ln(1-u) * mean`，`u` 取自 `java.util.Random(seed)`。
- `u < longChance` 时返回 `longMs`（长停），不再叠加指数值。
- 返回值下限 200 ms、上限 `longMs`，防止极端值把一次运行拖死。
- 同一个 `Cadence` 实例连续取值，序列不重复播种。

## Runner 接线

- 构造参数加 `cadence: Cadence? = null`。
- **只在执行动作之前等待**（`tap` / `long` / `type` / `submitProof` 之前的步骤边界）；`launch` 与非动作步骤不等。
- `cadence == null` 时行为与现在完全一致（既有测试不受影响）。

## 验收

`./gradlew.bat --offline :core:test --tests '*CadenceTest*'`

1. 同 seed 两次构造，前 20 个 `nextDelayMs` 完全一致；不同 seed 前 20 个不完全一致。
2. 取 10 000 个样本：中位数落在 `[0.6×mean, 0.75×mean]`（指数分布 p50 ≈ 0.693×mean）。
3. 10 000 个样本里 `longMs` 出现次数占 `[3%, 7%]`。
4. 所有返回值都在 `[200, longMs]`。
5. `Runner` 传 `cadence` 时，**动作步骤数量 - 1** 次 `sleep` 被调用（`launch` 不等）；传 `null` 时零次。
6. 全量 `:core:test` 不挂（现有 129 条）。

## 禁止

- 不加依赖；不碰 `docs/`、`app/`；不改既有动作语义。
- 不在 `Cadence` 里读系统时钟或 `Thread.sleep`（必须注入）。
- 测试不许真睡：`sleep` 用记账 lambda。

## 回执

`reports/T-020.md`：退出码、每条用例实际观察值、改动文件。
