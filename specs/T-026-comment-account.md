# T-026 评论号显式指定（App 输入 + 包内切号/跳过）

## 目标

评论只在一个号上做，但「哪个号」由用户在 App 里填，不用程序猜。没填或名字不在账号列表就跳过评论并说明原因。

## 接口（逐字）

1. **App**（`MainActivity`）：每个平台一个输入框，标题固定为
   `抖音评论号账号名` / `小红书评论号账号名`；随输入自动保存（`SharedPreferences`，键
   `commentAccount.douyin` / `commentAccount.xhs`），重启后回填。
2. **任务变量**：`TaskVariables` 增加可选参数 `commentAccount: String?`，写进 `task.commentAccount`
   （空字符串表示没填）。其它变量不变。
3. **任务包**（`packs/douyin-comment.json`、`packs/xhs-comment.json`）在读完账号之后插入：

```json
{"when":"task.commentAccount == ''","then":[
  {"do":"assert","with":{"expr":"false","message":"未输入<平台>评论号账号名，已跳过评论"}}]},
{"when":"!(task.commentAccount in accounts)","then":[
  {"do":"assert","with":{"expr":"false","message":"{task.commentAccount} 不在账号列表（现有 {accounts}）"}}]},
{"do":"tap","target":{"intent":"切到评论号","find":[{"text":"{task.commentAccount}"}]},
 "timeoutMs":6000,"ifRetry":2,"ifMissing":"切不到评论号 {task.commentAccount}"}
```

切完号再继续原有流程（豆包 → 笔记 → 评论）。`<平台>` 分别是 `抖音` / `小红书`。

## 验收

```
$env:JAVA_HOME="C:\Users\R_Crusoe\.jdks\jbr-21.0.11"
.\gradlew.bat --offline :core:test ; .\gradlew.bat --offline :app:assembleDebug
```

1. `TaskVariablesTest` 加两条：有/无 `commentAccount`（后者为 `""`）。
2. 两个包通过内置包校验（`shipped packs validate`）。
3. 全量 `:core:test` 不挂（现有 171 条）。
4. 表达式能力若缺 `in` 的列表成员判断或字符串拼接，先报告再决定，不要自行改语义。

## 禁止

- 不加依赖；不改 `docs/`、`specs/`；不改 finder/动作语义；不 commit。
- 不猜评论号（不取第一个、不取当前号）。
- 输入值为空时不得切换账号。

## 回执

`reports/T-026.md`：两条命令退出码、新增测试观察值、改动文件、`in` 是否原生可用。
