# T-013 会话存储 + SiteHttp 适配器（core）

## 目标

让 pack 的 `http` 步骤能在真机上跑：把已登录的会话接到 `run.Http` 上，401 时用 refresh token 续一次。

## 接口（逐字）

```kotlin
package dev.phoneagent.core.site

/** 会话的持久化：Android 侧用 SharedPreferences，测试用内存。 */
interface SessionStore {
    fun load(): Session?
    fun save(session: Session)
}

/**
 * 把 [Client] 的会话接到 pack 的 Http 上：请求自动带 Bearer，
 * 401 时刷新一次并重试；刷新后写回 [store]。
 */
class SiteHttp(
    private val client: Client,
    private var session: Session,
    private val store: SessionStore,
    private val transport: Transport,
) : dev.phoneagent.core.run.Http {
    override val userId: String
    override fun send(request: HttpRequest): HttpResponse
}
```

行为：

1. `userId` = 当前会话的 `userId`。
2. `send`：复制请求头，加 `Authorization: Bearer <accessToken>`，用 `transport` 发出。
3. 返回 401 时：调 `client.refresh(session)`；成功则 `store.save(新会话)`、更新字段、**重试一次**；失败则原样返回那次 401。
4. 只重试一次，不递归。

## 验收

`./gradlew.bat --offline :core:test --tests '*SiteHttpTest*'`

1. 正常请求：发出的请求头里有 `Authorization: Bearer <token>`，返回值原样透传。
2. 401 → 刷新成功 → 重试那次带着**新 token**，且 `store` 收到新会话。
3. 401 → 刷新失败 → 返回原始 401，`store` 没有被写。
4. 刷新后重试仍 401 → 不再重试（transport 只被调两次）。
5. `userId` 跟随刷新后的会话。
6. 全量 `:core:test` 不挂（现有 114 条）。

## 禁止

- 不加依赖；不碰 `docs/`、`app/`；不改 `Client` 现有方法语义。
- 不在 core 里碰 Android 类型（`SharedPreferences` 等）。
- 测试不出现真实域名、token。

## 回执

`reports/T-013.md`：退出码、每条用例实际观察值、改动文件。
