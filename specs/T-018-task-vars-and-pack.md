# T-018 任务变量注入 + 第一张真任务包

## 目标

让网站上的任务真的能跑：从 `Client.tasks()` 取一条，按任务名算出动作集合，拼成 `initial` 变量喂给 Runner；配一张抖音任务包，跑到 `submitProof` 收尾。

## 接口（逐字）

```kotlin
package dev.phoneagent.core.site

/** 把一条网站任务摊成 pack 能用的变量。动作集合只看任务名里出现了哪些动作，不看数量。 */
fun taskVariables(task: Task, quota: Quota): Map<String, JsonElement>
```

返回形状：

```json
{"task": {"id": "...", "name": "...", "platform": "抖音",
          "linkUrl": "https://v.douyin.com/…",
          "actions": {"like": true, "favorite": true, "follow": true, "comment": false}}}
```

- `linkUrl` 为 null 时给空串。
- `actions` 的取值：`quota.like > 0` 之类；`forward` 不进 `actions`（暂不支持）。

## 新任务包 `packs/douyin-task.json`

```json
{"schemaVersion": 1, "id": "douyin-task", "version": "0.1.0", "author": "phone-agent",
 "requires": ["com.ss.android.ugc.aweme"], "needs": [],
 "steps": [
   {"do": "launch", "app": "com.ss.android.ugc.aweme", "with": {"url": "{task.linkUrl}"}},
   {"when": "task.actions.like", "then": [{"do": "tap", "target": {"find": [{"desc": "未点赞"}]}}]},
   {"when": "task.actions.favorite", "then": [{"do": "tap", "target": {"find": [{"desc": "未选中，收藏"}]}}]},
   {"when": "task.actions.follow", "then": [{"do": "tap", "target": {"find": [{"text": "关注", "exact": true}]}}]},
   {"do": "submitProof", "with": {"taskId": "{task.id}"}}
 ]}
```

## MainActivity

加一个按钮「跑一条网站任务」：已登录时取 `tasks()` 里第一条 `status == active` 的任务，用 `taskVariables` + `Quota` 拼 `initial`，跑 `douyin-task`；没有任务或没登录时在状态行说明。

## 验收

1. `./gradlew.bat --offline :core:test --tests '*TaskVariablesTest*'` 通过：
   - `"赞藏各300,评论100"` → like/favorite/comment 为 true、follow 为 false
   - `linkUrl` 为 null → 空串
   - 任务名里一个动作都没有 → 四个都是 false
2. `./gradlew.bat --offline :core:test` 不挂（现有 126 条），其中「内置包校验」会把新包一起验过。
3. `./gradlew.bat --offline :app:compileDebugKotlin` 通过。

## 禁止

- 不加依赖；不碰 `docs/`；不改 `Runner` / `Client` 语义。
- 包里不写真实任务 id、不写真实短链。
- 测试不出现真实域名。

## 回执

`reports/T-018.md`：三条命令退出码、改动文件、真机待确认项。
