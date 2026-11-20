# T-022 评论文本后处理（人味噪声 + 长度分档）

## 目标

把豆包给的干净句子变得不那么整齐。规则照 `D:\comment-bot\specs\T-116-humanize.md` 与 `T-109-length-mix.md` 移植，**全部由 seed 决定，可复现**。

## 接口（逐字）

```kotlin
package dev.phoneagent.core.text

/** 一条评论的噪声规则统计，便于观察命中情况。 */
data class HumanizeStats(val typo: Int, val repeat: Int, val punct: Int, val split: Int, val drop: Int, val kaomoji: Int)

class Humanizer(seed: Long) {
    /** 单句加噪：每条最多命中 2 条规则；返回结果与统计（统计累加到内部计数）。 */
    fun one(line: String): String

    /** 整批加噪，返回同样顺序的结果。 */
    fun batch(lines: List<String>): List<String>

    /** 累计命中统计，键是规则名（`typo`/`repeat`/`punct`/`split`/`drop`/`kaomoji`）。 */
    fun stats(): Map<String, Int>
}

/** 长度分档：短 ≤10 字、中 11–20、长 ≥21（去标点后计数）。 */
enum class LengthBand { SHORT, MEDIUM, LONG }

fun bandOf(line: String): LengthBand

/** 按 `3:5:2` 取样；不够的档用其它档补足，总数等于 [count]。 */
fun mixByLength(lines: List<String>, count: Int, weights: List<Int> = listOf(3, 5, 2), random: java.util.Random = java.util.Random(0)): List<String>
```

## 规则（顺序固定，命中 2 条即停）

| 规则 | 触发条件 | 概率 | 做法 |
|---|---|---|---|
| 颜文字 | 去标点后 ≤10 字 | 10% | 句尾追加，取自固定表 |
| 缺标点 | 句末有 `。！？` | 25% | 去掉一个 |
| 多标点 | 句末是 `。！？` | 8% | 重复成 `。。`/`！！`/`？？` 或加 `……` |
| 断句 | 句中有 `，` | 10% | 第一个逗号换成换行 |
| 重复字 | 句长 ≥6 | 5% | 随机一个汉字重复一次 |
| 同音错字 | 去标点后 ≥15 字 | 4% | 换 1 个字，只用固定表：`的/得`、`在/再`、`那/哪`、`看/刊`、`买/卖`、`是/事` |

颜文字表：`(๑•̀ㅂ•́)و✧` `(｡･ω･｡)` `orz` `233` `awa` `QAQ`。

## 验收

`./gradlew.bat --offline :core:test --tests '*HumanizeTest*'`

1. 同 seed 两次构造，`batch(同上输入)` 逐行相同；不同 seed 至少有 1 行不同。
2. 1000 条样本：**没有一条同时命中 3 条规则**（用 `stats()` 增量 + 单条比对验证）。
3. 错字只改 1 个字、且只出现在长度 ≥15 的句子里；数字与 emoji 不被改动。
4. `bandOf`：`"好"`→SHORT、`"这个真好看啊我说实话"`→MEDIUM、`"今天这个真的太好看了吧我完全没想到"`→LONG。
5. `mixByLength(30, weights=3:5:2)` 总数恰为 30；某档不足时用其它档补足，不报错。
6. 全量 `:core:test` 不挂（现有 141 条）。

## 禁止

- 不加依赖；不碰 `docs/`、`app/`；不改任何既有代码。
- 错字只换 1 个字，不许改数字/emoji/拉丁字母。
- 测试里不出现真实评论内容，用合成句子。

## 回执

`reports/T-022.md`：退出码、每条用例实际观察值、改动文件。
