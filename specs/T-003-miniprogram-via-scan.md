# T-003 小程序码：扫一扫路径（分三段）

## 目标

`image` 类任务只给一张小程序码图。用「下载 → 写相册 → 微信扫一扫 → 相册选取 → 识别」进店，进店后核对是不是目标商品。分三段，逐段验收，前一段绿了才做下一段。

| 段 | 内容 | 在哪验 |
|---|---|---|
| **A** | 相册写入与清理（接口 + 纯逻辑 + Android 实现） | `:core:test` + 真机一次 |
| B | 系统选图器里选最新一张 | 真机 |
| C | 微信扫一扫的相册入口（自绘页面，坐标） | 真机 |

## 本段（A）接口（逐字）

```kotlin
package dev.phoneagent.core.media

/** 把图片字节写进系统相册，返回可删除句柄（content URI 字符串）。 */
interface MediaLibrary {
    fun saveImage(bytes: ByteArray, displayName: String): Result<String>
    fun deleteImage(handle: String): Boolean
}

/** 下载任务图片：走注入的传输，自己不联网。 */
fun interface BinaryTransport { fun get(url: String): Result<ByteArray> }

/**
 * 一次图片任务的生命周期：下载 → 命名 → 存 → 返回句柄；用完删除。
 * 命名规则 `<taskId>-<yyyyMMdd-HHmmss>.jpg`，只用字母数字和连字符。
 */
class ImageInbox(private val library: MediaLibrary, private val transport: BinaryTransport) {
    fun stage(taskId: String, url: String, now: Long): Result<String>
    fun release(handle: String): Boolean
}
```

## 验收

1. `./gradlew :core:test --tests '*ImageInboxTest*'` 通过：
   - 命名符合规则、同任务连跑两次不撞名
   - 下载失败 → `Result.failure`，不调 `saveImage`
   - 保存失败 → failure 且透出原因
   - `release` 调用后不再持有句柄
2. `./gradlew :core:test` 全绿。
3. `app` 侧 `PictureLibrary` 实现编译通过（`:app:compileDebugKotlin`），真机写一张删一张由人工确认。

## 禁止

- 不加依赖；`app` 实现只用 `MediaStore`，API 29+ 不申请存储权限。
- 不碰 `docs/`、不改 `Runner`/`Builtins`（本段不进任务包）。
- 代码与测试里不出现真实站点域名、真实任务 id。

## 回执

`reports/T-003a.md`：两/三条命令的退出码、每条用例的实际观察值、改动文件。
