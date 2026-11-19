package dev.phoneagent.core.media

import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** 把图片字节写进系统相册，返回可删除句柄（content URI 字符串）。 */
interface MediaLibrary {
    fun saveImage(bytes: ByteArray, displayName: String): Result<String>
    fun deleteImage(handle: String): Boolean
}

/** 下载任务图片：走注入的传输，自己不联网。 */
fun interface BinaryTransport { fun get(url: String): Result<ByteArray> }

private val NAME_STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC)

/**
 * 一次图片任务的生命周期：下载 → 命名 → 存 → 返回句柄；用完删除。
 * 命名规则 `<taskId>-<yyyyMMdd-HHmmss>.jpg`，只用字母数字和连字符。
 */
class ImageInbox(private val library: MediaLibrary, private val transport: BinaryTransport) {
    fun stage(taskId: String, url: String, now: Long): Result<String> =
        transport.get(url).fold(
            onSuccess = { bytes -> library.saveImage(bytes, "$taskId-${NAME_STAMP.format(Instant.ofEpochMilli(now))}.jpg") },
            onFailure = { Result.failure(it) },
        )

    fun release(handle: String): Boolean = library.deleteImage(handle)
}
