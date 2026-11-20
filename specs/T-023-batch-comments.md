# T-023 批量评论：读整段 + 拆行 + 逐条发

## 目标

一次豆包回复拿到 N 条评论，逐条发进同一条视频的评论区。N = 该平台账号总数（由包内 `collect` 数出）。

## 接口（逐字）

```kotlin
// 新 finder：把屏幕上所有文字按自上而下拼接，段间用换行
"allText" to Finder(::allText)

// Expr 新函数：按行拆成字符串数组（去掉首尾空白与空行，最多 200 行）
lines(x)   // 类型：string -> ListOf(STRING)
```

- `allText`：`{"allText": {"region": [左, 上, 右, 下]}}`，`region` 是屏幕比例矩形（0–1，可省略＝整屏）。
  只取落在该矩形里的节点文字，按 `bounds.top` 升序、同 top 按 `left`，用 `\n` 连接；
  **跳过长度 <2 的单字噪音**（如计数器 `50`）。
  **必须给 region**：整屏会把豆包的标题栏、按钮文字当成评论行。
- `lines(x)`：中文与英文标点都当普通字符，只按 `\n` 拆；连续空行合并。

## 任务包 `packs/douyin-comment.json`（重写）

顺序：

1. `launch` 抖音 → `tap` 我 → `tap` 切换账号 → `collect` 账号列表存 `accounts` → `back` 退出面板
2. `let` `n = size(accounts)`（至少 1，取不到时为 1）
3. `launch` 豆包 → `tap` 输入框 → `type` 提示词（含 `{n}`）→ `tap` 发送
4. `tap` finder `allText`（`region: [0, 0.12, 1, 0.9]`，避开标题与底部输入栏）存 `raw`
5. `let` `all = lines(raw)`
6. `launch` 抖音 `{task.url}` → 暂停 → 评论面板 → `forEach all` 作为 `c`（`max: size(all)`）：
   `tap` 输入框 → `type` `{c}` → `tap` 发送 → 等 300ms（用 `timeoutMs` 不行，靠 cadence）
7. 关面板

提示词里数量用 `{n}`：`根据下面这条抖音口令写 {n} 条真实用户评论，每行一条…`（其余照所有者给的原文）。

## 验收

`./gradlew.bat --offline :core:test --tests '*AllTextTest*' --tests '*ExprTest*'`

1. `allText`：三块文字（top 100/200/50）→ 输出按 100、200、50 排序并用换行连接；单字噪音被跳过；**给定 region 时，矩形外的文字不出现**。
2. `lines("a\n\n b \nc")` → `["a","b","c"]`。
3. `lines` 对 300 行输入只返回前 200 行。
4. `size(lines(x))` 在类型检查里返回 NUMBER；`lines(数字)` 加载时报错。
5. `packs/douyin-comment.json` 通过「内置包校验」，且 `{n}` 在提示词里被正确引用。
6. 全量 `:core:test` 不挂（现有 146 条）。

## 禁止

- 不加依赖；不碰 `docs/`；不改既有 finder 语义。
- `allText` 不读截图、不做 OCR，只读界面树里的文字。
- 测试用合成文本，不用真实评论。

## 回执

`reports/T-023.md`：退出码、每条用例实际观察值、改动文件。
