# T-007 提交记录 insert

## 目标

`core/site` 增加提交能力：把“某任务的某张截图”写成一条 `submissions` 记录，返回记录 id。这是“跑完一个号”的最后一步。

## 接口（逐字）

```kotlin
class Client(/* 现有参数不变 */) {
    /** 写一条提交记录；成功返回记录 id。重复提交由站点拒绝，按 failure 返回。 */
    fun submit(session: Session, taskId: String, imagePath: String, source: String = "manual"): Result<String>
}
```

- `POST <base>/rest/v1/submissions`
- 头：`Authorization: Bearer <accessToken>`、`apikey: <anonKey>`、`Content-Type: application/json`、`Prefer: return=representation`
- 体：`{"task_id": …, "user_id": <session.userId>, "image_path": …, "source": …}`
- 2xx 且返回数组非空 → `Result.success(id)`
- 2xx 但空数组 → failure，message 说明“站点没有返回记录”
- 非 2xx → failure，message 带站点原文（截断 300 字），状态码保留在 `SiteException.status`

## 验收

`./gradlew.bat --offline :core:test --tests '*SubmitTest*'`

1. 请求形状：`POST`、路径以 `/rest/v1/submissions` 结尾、四个头齐全、体里的 `task_id`/`user_id`/`image_path`/`source` 值正确。
2. 201 + `[{"id":"s-1"}]` → success `"s-1"`。
3. 201 + `[]` → failure。
4. 409 + `{"message":"duplicate"}` → failure，message 含 `duplicate`。
5. 全量 `:core:test` 不挂（现有 89 条）。

## 禁止

- 不加依赖；不改既有方法语义。
- 不碰 `docs/`、`app/`；测试不出现真实域名、token、任务 id。
- 不在测试里写“先查再写”的逻辑——去重是调用方的事，本卡只提供单次 insert。

## 回执

`reports/T-007.md`：退出码、每条用例实际观察值、改动文件。
