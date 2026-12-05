package dev.phoneagent.app

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import dev.phoneagent.core.media.MediaLibrary

/**
 * `MediaStore` 相册实现：写进 `Pictures/PhoneAgent`，走 `IS_PENDING` 流程。minSdk 30（> 29）下
 * 这条路径不需要任何存储权限。
 */
class PictureLibrary(private val context: Context) : MediaLibrary {
    override fun saveImage(bytes: ByteArray, displayName: String): Result<String> = runCatching {
        val resolver = context.contentResolver
        val pending = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, if (displayName.endsWith(".png", ignoreCase = true)) "image/png" else "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/PhoneAgent")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, pending)
            ?: throw IllegalStateException("相册拒绝创建 $displayName")
        runCatching {
            resolver.openOutputStream(uri)?.use { it.write(bytes) } ?: throw IllegalStateException("打不开 $uri 的输出流")
            resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
        }.onFailure {
            // Half-written row: drop it rather than leave a pending ghost in the album.
            resolver.delete(uri, null, null)
            throw it
        }
        uri.toString()
    }

    override fun deleteImage(handle: String): Boolean =
        runCatching { context.contentResolver.delete(Uri.parse(handle), null, null) > 0 }.getOrDefault(false)
}
