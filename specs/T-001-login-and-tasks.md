# T-001 登录与拉取任务

## 目标

`core` 新增 `site/` 子包：GoTrue 密码登录拿 token、401 时刷新、拉 `tasks`。全部走注入的传输函数，测试脚本化，不碰 Android。

## 接口（逐字）

```kotlin
package dev.phoneagent.core.site

fun interface Transport { fun send(request: HttpRequest): HttpResponse }

data class Credentials(val account: String, val password: String)

data class Session(val accessToken: String, val refreshToken: String, val userId: String, val expiresAtMs: Long)

data class Task(val id: String, val name: String, val platform: String, val points: Int,
                val status: String, val linkType: String, val linkUrl: String?, val deadline: String?)

class Client(private val base: String, private val domain: String, private val transport: Transport) {
    fun login(credentials: Credentials): Result<Session>
    fun refresh(session: Session): Result<Session>
    fun tasks(session: Session): Result<List<Task>>
}
```

- `base` 站点根，不带尾斜杠；`domain` 是账号映射邮箱的后缀。
- 邮箱规则：`"acc-" + account.lowercase().filter { it.isLetterOrDigit() } + "@" + domain`。
- `HttpRequest` / `HttpResponse` 复用 `run/` 里已有的定义，不另建。

## 验收

1. `./gradlew :core:test --tests '*LoginTest*'` 通过；用例覆盖：
   - 200 → 四个字段都解析正确；401 → failure 且 message 含站点 `msg`
   - body 非 JSON → failure，不抛异常
   - `tasks` 0 条 → 空列表；2 条 → 顺序与站点一致；`link_url` 为 null 不报错
   - `refresh` 用 refresh_token 换新 token，失败返回 failure
2. `./gradlew :core:test` 全绿，既有用例不许挂。

## 禁止

- 不加新依赖；不改 `run/Http.kt` 与 `pack/` 的现有语义。
- 不写 `app/` 代码，不碰 `docs/`。
- 代码与测试里不出现真实域名、账号、token。

## 回执

写 `reports/T-001.md`：退出码、每条用例的实际观察值、改动的文件清单。不贴代码。
