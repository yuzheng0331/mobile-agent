# T-014 Android 接线：会话存储、HTTP 传输、登录入口

## 目标

让 App 能真的登录并让 pack 的 `http` 步骤跑起来：登录态存 SharedPreferences，请求走 `HttpURLConnection`，`MainActivity` 把 `SiteHttp` 传给 `Runner`。

## 接口（逐字）

```kotlin
// app/src/main/java/dev/phoneagent/app/site/PrefsSessionStore.kt
class PrefsSessionStore(context: Context) : SessionStore {
    override fun load(): Session?
    override fun save(session: Session)
}

// app/src/main/java/dev/phoneagent/app/site/UrlConnectionTransport.kt
class UrlConnectionTransport : Transport   // 支持 bodyBytes、不跟随重定向、响应超 1MB 截断

// app/src/main/java/dev/phoneagent/app/site/SiteConfig.kt
data class SiteConfig(val base: String, val domain: String, val anonKey: String)
class SiteConfigStore(context: Context) { fun load(): SiteConfig?; fun save(config: SiteConfig) }
```

- `PrefsSessionStore` 用 `SharedPreferences` 存 `accessToken / refreshToken / userId / expiresAtMs`，JSON 序列化。
- `UrlConnectionTransport` 用 `HttpURLConnection`：`bodyBytes` 非空走 POST 字节体，否则 POST 字符串体；**不允许自动重定向**（`instanceFollowRedirects = false`）；响应超过 `run.MAX_RESPONSE_CHARS` 截断。
- `SiteConfig` 由用户在首次使用时填（base / domain / anonKey），存在 SharedPreferences；**不写进仓库**。

## 验收

1. `./gradlew.bat --offline :app:compileDebugKotlin` 通过。
2. `./gradlew.bat --offline :core:test` 不挂（现有 119 条）。
3. `MainActivity` 里：有会话时 `Runner(device, http = SiteHttp(...))`；没有会话时 `http = null`（现状不变）。
4. 登录入口：一个按钮 + 两个输入框（账号、密码）＋ 一个「服务器设置」入口（base / domain / anonKey）。登录成功写 store，失败把站点原文显示在状态行。
5. 真机：填好配置 → 登录成功 → 状态行显示账号 id；杀掉进程重开，状态行仍显示已登录。（人工确认，写进回执）

## 禁止

- 不加依赖；不碰 `docs/`；不改 `core` 里任何文件（本卡只动 `app/`）。
- 不把真实 base / domain / anonKey 写进代码或资源文件。
- 不提交真实账号密码。

## 回执

`reports/T-014.md`：两条命令退出码、改动文件、真机待确认项清单。
