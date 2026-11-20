# T-019 进度表：任务级断点续跑与去重

## 目标

记住“哪个平台的哪个账号做过哪条任务”。交卷前先查：做过就不再上传、不再写记录；中断后重跑能跳过已完成的组合。

## 接口（逐字）

```kotlin
package dev.phoneagent.core.progress

/** 一条进度：(平台, 账号, 任务)。 */
data class ProgressKey(val platform: String, val account: String, val taskId: String)

/** 持久化：Android 侧用 SharedPreferences 存一段 JSON，测试用内存。 */
interface ProgressStore {
    fun load(): Map<String, String>
    fun save(all: Map<String, String>)
}

class Progress(private val store: ProgressStore) {
    /** 这条组合是否已经交过卷。 */
    fun isDone(key: ProgressKey): Boolean
    /** 记一条状态（`uploaded` / `failed`），合并写回。 */
    fun mark(key: ProgressKey, state: String)
}
```

- 键的序列化：`platform + "|" + account + "|" + taskId`；账号或任务里出现 `|` 时替换成 `_`。
- `isDone` 只认状态 `uploaded`；`failed` 不算完成，下次照样尝试。
- 读不出来（空 store / 坏 JSON）→ 当成空进度，不抛异常。

## app 侧接线

- 新增 `PrefsProgressStore`（SharedPreferences，键 `progress`，值是 JSON）。
- `SiteProof` 增加参数 `progress: Progress`、`platform: String`、`account: String`：
  - 交卷前 `isDone` → 直接 `Result.success("已交过")`，**不截图、不上传、不写记录**；
  - 成功后 `mark(..., "uploaded")`；失败 `mark(..., "failed")` 再返回 failure。
- `MainActivity` 用 `task.platform` 作平台、`session.userId` 作账号（账号维度等切号做了再换）。

## 验收

`./gradlew.bat --offline :core:test --tests '*ProgressTest*'`

1. 空 store → `isDone` 为 false。
2. `mark(key,"uploaded")` 后 `isDone(key)` 为 true。
3. `mark(key,"failed")` 后 `isDone(key)` 仍为 false（下次重试）。
4. 三条不同的 key 互不影响；`save` 后重新构造 `Progress` 仍读得到。
5. 含 `|` 的账号或任务 id 不会串键。
6. 全量 `:core:test` 不挂（现有 129 条）。

## 禁止

- 不加依赖；不碰 `docs/`；不改 `Proof` 接口语义（只是实现里查进度）。
- 进度文件不记任何界面文字或截图。
- 测试不出现真实平台名、账号、任务 id。

## 回执

`reports/T-019.md`：退出码、每条用例实际观察值、改动文件。
