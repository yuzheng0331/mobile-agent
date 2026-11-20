# T-011 `launch` 支持 URL

## 目标

`launch` 现在只能按包名启动。有些任务要先打开一个具体页面（抖音口令里的 `https://v.douyin.com/…` 短链），需要带 URL 启动。

## 接口（逐字）

```kotlin
interface Device {
    /* …现有方法不变… */
    fun launch(packageName: String, url: String? = null): Boolean
}
```

```json
{"do": "launch", "app": "com.ss.android.ugc.aweme", "with": {"url": "https://v.douyin.com/xxx/"}}
{"do": "launch", "app": "com.tencent.mm"}
```

- `url` 为空或没写 → 与现在完全一致（按包名启动）。
- 有 `url` → `Intent(ACTION_VIEW, Uri.parse(url))` + `setPackage(app)`，失败返回 false。
- `Validator.misplaced` 把 `with` 也放开给 `launch`；`with.url` 必须是字符串，出现 `with` 里其它键报错。

## 验收

`./gradlew.bat --offline :core:test --tests '*LaunchUrlTest*'`

1. 不带 `with` → 假设备收到 `(包名, null)`。
2. 带 `{"url":"https://example.test/x"}` → 收到 `(包名, 该字符串)`。
3. `with.url` 不是字符串（数字）→ `validate` 报错。
4. `with` 里有 `url` 以外的键 → `validate` 报错。
5. 全量 `:core:test` 不挂（现有 105 条）。

## 禁止

- 不加依赖；不碰 `docs/`；不改其它动作与 `type` 的 `with` 语义。
- `app` 侧只改 `AgentService.launch`，其它行为不动。
- 测试不出现真实域名/真实短链，用 `https://example.test/x`。

## 回执

`reports/T-011.md`：退出码、每条用例实际观察值、改动文件。
