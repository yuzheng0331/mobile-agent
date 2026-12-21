package dev.phoneagent.app.site

import android.graphics.Bitmap
import dev.phoneagent.core.progress.Progress
import dev.phoneagent.core.progress.ProgressKey
import dev.phoneagent.core.run.Device
import dev.phoneagent.core.run.Pixels
import dev.phoneagent.core.run.Proof
import dev.phoneagent.core.site.Client
import dev.phoneagent.core.site.SiteHttp
import java.io.ByteArrayOutputStream
import dev.phoneagent.core.site.submissionMarker

/** [Proof] 的手机实现：截图 → JPEG → 上传 → 提交记录 (T-017)；交卷前先查进度去重 (T-019)。 */
class SiteProof(
    private val device: Device,
    private val client: Client,
    private val siteHttp: SiteHttp,
    private val progress: Progress,
    private val platform: String,
    private val markerTasks: PrefsMarkerTasks,
) : Proof {
    override fun submit(taskId: String): Result<String> =
        Result.failure(IllegalArgumentException("提交凭证需要账号和实例"))

    override fun submit(taskId: String, account: String, instance: String): Result<String> {
        if (account.isBlank() || instance.isBlank()) return Result.failure(IllegalArgumentException("提交凭证需要账号和实例"))
        val key = ProgressKey(platform, account, taskId, instance)
        if (progress.isDone(key)) return Result.success("已交过")

        val session = siteHttp.current()
        val pixels = device.capture().screenshot ?: return Result.failure(Exception("没有截到屏"))
        var bytes: ByteArray? = jpeg(pixels)
        val uploaded = client.upload(session, bytes!!, dir = "${session.userId}/tasks/$taskId/${submissionMarker(platform, instance, account)}")
        bytes = null // E1: 上传成功即释放，内存里最多保留 2 张
        val url = uploaded.getOrElse {
            progress.mark(key, "failed")
            return Result.failure(it)
        }
        val submitted = client.submit(session, taskId, url)
        if (submitted.isSuccess) markerTasks.add(taskId)
        progress.mark(key, if (submitted.isSuccess) "uploaded" else "failed")
        return submitted
    }

    private fun jpeg(pixels: Pixels): ByteArray {
        val bitmap = Bitmap.createBitmap(pixels.argb, pixels.width, pixels.height, Bitmap.Config.ARGB_8888)
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out)
        bitmap.recycle()
        return out.toByteArray()
    }
}

/** 测试模式：不截图、不上传、不写提交记录，直接算成功。 */
object DryProof : Proof {
    override fun submit(taskId: String): Result<String> = Result.success("dry-run")
}
