# T-009 读回复：`longestText` 找法 + 屏幕步骤的 `save`

## 目标

把屏幕上的文字（豆包的回复）读进变量，供下一条 `type` 写进评论框。只留在内存。

## 接口（逐字）

```kotlin
// Builtins 新增一个找法
"longestText" to Finder { frame, _, _, _ -> /* 见规则 */ }

// 用法
{"do": "tap", "target": {"find": [{"longestText": true}]}, "save": "reply"}
{"do": "tap", "target": {"find": [{"text": "发送"}]}}          // 对照组：没有 save
```

规则：

- 在帧的整棵树里遍历所有节点，取 `text`（没有就 `desc`）**最长**的一个，长度 < 8 视为没找到。
- **跳过 `EditText`** 和它的子节点（输入框里的占位符不算回复）。
- 命中后：目标节点就是那个节点，同时把它的文字交给步骤的 `save`。

`save` 的扩展（本条卡的重点）：

- 屏幕步骤命中节点后，若 `step.save != null`，把该节点的文字写进变量。
- **不许把文字放进 `StepTrace`**（I3：轨迹不承载内容）。用 `Runner` 的一个私有字段中转，命中后立刻写进 `vars`，用完清空。
- 目标是坐标（没有节点）→ 返回 `ACTION_FAILED`，原因里写明“坐标没有文字可读”。
- `Validator.misplaced` 里把 `save` 也对屏幕步骤放开（目前只放 `http`）。

## 验收

`./gradlew.bat --offline :core:test --tests '*SaveTextTest*'`

1. 帧里有一个 12 字节点和一个 30 字节点 → 命中 30 字那个。
2. 帧里只有 `EditText` 且文字很长 → 不命中（`MISSING`）。
3. 最长文字只有 5 字 → 不命中。
4. `save` 生效的证明：接一个 `{"when": "{reply} == '目标文字'", "then": [...]}`，分支确实走了（用结果码或后续动作区分）。
5. 全量 `:core:test` 不挂（现有 97 条）。

## 禁止

- 不加依赖；不碰 `docs/`；不改 `type` 与既有找法语义。
- **不得让任何文字进入 `StepTrace`、`Outcome` 或日志**。
- 测试不出现真实评论内容；用 `测试回复文字` 这类假串。

## 回执

`reports/T-009.md`：退出码、每条用例实际观察值、改动文件。
