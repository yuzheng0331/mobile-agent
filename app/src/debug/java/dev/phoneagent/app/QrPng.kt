package dev.phoneagent.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import dev.phoneagent.core.qr.QrCode
import java.io.ByteArrayOutputStream

/**
 * 把二维码矩阵画成 PNG：白底黑块 + 静区（quiet zone）。
 *
 * 静区是规范要求：四周留 4 个模块的白边，否则相机会把旁边的图案当成码的一部分而识别失败。
 * 只用于「链接 → 二维码 → 相册 → 微信扫一扫」这条路，图存在内存里，写完立刻释放。
 */
object QrPng {
    fun render(matrix: QrCode.Matrix, quiet: Int = 4, scale: Int = 12): ByteArray {
        val side = (matrix.size + quiet * 2) * scale
        val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val paint = Paint().apply { color = Color.BLACK }
        for (y in 0 until matrix.size) {
            for (x in 0 until matrix.size) {
                if (!matrix[x, y]) continue
                val left = ((x + quiet) * scale).toFloat()
                val top = ((y + quiet) * scale).toFloat()
                canvas.drawRect(left, top, left + scale, top + scale, paint)
            }
        }
        return ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            bitmap.recycle()
            out.toByteArray()
        }
    }
}
