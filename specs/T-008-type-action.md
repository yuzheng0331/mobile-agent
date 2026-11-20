# T-008 输入动作 `type`

## 目标

给目标控件写入文字（评论、口令、搜索词）。走 `ACTION_SET_TEXT` 直接写节点，不弹输入法、不经过用户输入法。

## 接口（逐字）

```kotlin
// Device 新增一个方法
interface Device {
    /* …现有方法不变… */
    /** 往 [target] 的控件写入 [text]；目标没有可编辑节点时返回 false。 */
    fun type(target: Target, text: String): Boolean
}
```

```json
{"do": "type", "target": {"find": [{"text": "发消息或按住说话"}]}, "with": {"text": "{comment}"}}
```

- 文字取自 `step.with["text"]`，**先做变量替换**（`{comment}` 这类占位符），再做写入。
- 变量替换放在 `Runner.screenStep` 里做，照 `http` 步骤现有的 `fill(...)` 用法；**不要**给 `Action` 加变量参数。
- 目标必须是有节点的控件；`at` 坐标点出来的空目标写入失败，返回 `Outcome.ACTION_FAILED`，原因里写明“坐标目标不能输入”。
- `with.text` 缺失或不是字符串 → `validate` 阶段报错。

## 验收

`./gradlew.bat --offline :core:test --tests '*TypeActionTest*'`

1. `{"do":"type","with":{"text":"你好 {c}"}}`，变量 `c=世界` → 假设备收到的字符串是 `你好 世界`。
2. 目标来自 `at`（无节点）→ 结果是 `ACTION_FAILED`，原因含“坐标”。
3. 缺 `with.text` → `validate` 报错（空帧 dry run 即可抛出）。
4. `with.text` 不是字符串（如数字）→ `validate` 报错。
5. 全量 `:core:test` 不挂（现有 93 条）。

## 禁止

- 不加依赖；不碰 `docs/`；不做 OCR、不模拟键盘事件。
- `app` 侧只实现 `Device.type`，不改其它行为；`ACTION_SET_TEXT` 失败要返回 false，不要抛异常。
- 测试不出现真实域名、任务 id、真实评论内容。

## 回执

`reports/T-008.md`：退出码、每条用例实际观察值、改动文件。
