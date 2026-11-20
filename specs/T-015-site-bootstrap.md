# T-015 站点地址进构建常量，登录只填账号密码

## 目标

去掉用户侧的“网站地址 / base / domain / anonKey”输入。站点地址来自构建期常量，其余三项在登录时从站点首页自动发现。

## 接口（逐字）

```kotlin
// app/build.gradle.kts
android.defaultConfig.buildConfigField("String", "SITE_URL", "\"<local.properties 里的值，缺省空串>\"")
android.buildFeatures.buildConfig = true

// app/src/main/java/dev/phoneagent/app/site/SiteBootstrap.kt
data class SiteEndpoints(val base: String, val domain: String, val anonKey: String)

/** 抓站点首页与 bundle，解析 base / 账号邮箱域名 / anon key。 */
class SiteBootstrap(private val transport: Transport) {
    fun discover(siteUrl: String): Result<SiteEndpoints>
}
```

- 从 `local.properties` 读 `SITE_URL`（该文件已 gitignore），**不写进任何入库文件**。
- `discover` 的三步：GET 首页 → 正则取 `<script type="module" … src="…">` → GET 该 js → 取
  1) `VITE_SUPABASE_URL`（取不到就退回 `https://backend.miaoda.online/projects/supabase\d+`）；
  2) 任意一个 `role=anon` 的 JWT；
  3) `acc-…@域名` 模板里的域名（正则 `acc-\$\{[^}]+\}[^@]*@([\w.-]+\.[a-z]{2,})`）。
- 任一步失败 → `Result.failure`，消息写清是哪一步（首页 / bundle / 地址 / 密钥 / 域名）。

## MainActivity 改动

- 删掉“服务器设置”对话框与网站地址输入。
- 登录时：`BuildConfig.SITE_URL` 为空 → 状态行写“未配置站点（local.properties 里加 SITE_URL）”；非空 → `discover` → `Client.login` → 存会话。
- 状态行在发现失败时显示具体哪一步失败。

## 验收

1. `./gradlew.bat --offline :app:compileDebugKotlin` 通过。
2. `./gradlew.bat --offline :core:test` 不挂（119 条）。
3. 在一个临时测试里用**离线 HTML/JS 字符串**验证 `discover` 的三条正则都能命中（`app` 侧没有单测目录就跳过，把正则留在 `SiteBootstrap` 里并写注释）。
4. 真机（人工）：`local.properties` 填 SITE_URL → 只输账号密码就能登录，状态行显示账号 id。

## 禁止

- 不加依赖；不碰 `docs/`、不碰 `core/`。
- 真实站点地址、anon key **不许出现在入库文件**里。
- 不改登录以外的界面行为。

## 回执

`reports/T-015.md`：两条命令退出码、改动文件、真机待确认项。
