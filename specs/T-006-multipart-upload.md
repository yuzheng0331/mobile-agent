# T-006 multipart 上传

## 目标

`core/site` 增加上传能力：把一段字节以 multipart 发给站点声明的上传接口，拿回站点返回的 URL。给“每个账号跑完 → 截图 → 上传”用。

## 接口（逐字）

```kotlin
// HttpRequest 追加一个可空字段，带默认值，不破坏现有构造
data class HttpRequest(
    val method: String,
    val url: String,
    val headers: Map<String, String>,
    val body: String?,
    val bodyBytes: ByteArray? = null,
)

class Client(/* 现有参数不变 */) {
    /** multipart 上传：[field] 是表单字段名，[dir] 是站点约定的落地目录。 */
    fun upload(session: Session, bytes: ByteArray, dir: String, field: String = "file"): Result<String>
}
```

- 请求头：`Authorization: Bearer <accessToken>`、`apikey: <anonKey>`、`Content-Type: multipart/form-data; boundary=<随机>`。
- 表单：`field` 一项（文件名 `upload.jpg`，`Content-Type: image/jpeg`）+ `dir` 一项。
- 成功（2xx）→ 解析 JSON 取 `url` 字段；缺字段或非 2xx → `Result.failure`，message 带站点原文（截断到 300 字）。

## 验收

`./gradlew.bat --offline :core:test --tests '*UploadTest*'`

1. 假 transport 收到的请求：头里有 `multipart/form-data; boundary=`、`Authorization`、`apikey`；body 字节里能按顺序找到两段（`file` 的 `filename=`、`dir` 的值）和收尾 `--<boundary>--`。
2. 2xx + `{"url":"https://x/y.jpg"}` → `Result.success("https://x/y.jpg")`。
3. 400 + `{"msg":"too large"}` → failure，message 含 `too large`。
4. 2xx 但缺 `url` → failure，不返回空串。
5. 全量 `:core:test` 不挂（现有 85 条）。

## 禁止

- 不加依赖（boundary 用 `java.util.UUID`，拼字节用 `ByteArrayOutputStream`）。
- 不改 `Http` 接口语义、不改 `run/Http.kt` 里既有的 `request()`。
- 不碰 `docs/`、`app/`；测试不出现真实域名、token、任务 id。

## 回执

`reports/T-006.md`：退出码、每条用例实际观察值、改动文件。
