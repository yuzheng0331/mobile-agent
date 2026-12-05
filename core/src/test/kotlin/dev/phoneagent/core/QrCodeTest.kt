package dev.phoneagent.core

import dev.phoneagent.core.qr.QrCode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 二维码编码器与参考实现（Python 的 `qrcode`）逐格对拍。
 *
 * 自己在 Kotlin 里写编码器的理由：视频号链接不是深链，只能靠扫一扫识别，而 App 不联网、不加载运行时代码，
 * 所以“链接 → 二维码”必须在手机本地算。对拍是唯一能证明它画得对的办法（画错了微信扫不出来）。
 */
class QrCodeTest {
    private val golden = Json.parseToJsonElement(
        File("src/test/resources/qr_golden.json").readText(),
    ).jsonObject

    private fun rowsOf(matrix: QrCode.Matrix) = (0 until matrix.size).map { y ->
        (0 until matrix.size).joinToString("") { x -> if (matrix[x, y]) "1" else "0" }
    }

    @Test
    fun `matches the reference implementation`() {
        for ((key, value) in golden) {
            val (text, eccName, mask) = key.split("|")
            val expected = value.jsonObject["rows"].let { element ->
                (0 until (element!! as kotlinx.serialization.json.JsonArray).size).map {
                    element[it].jsonPrimitive.content
                }
            }
            val matrix = QrCode.encode(
                text,
                if (eccName == "L") QrCode.Ecc.L else QrCode.Ecc.M,
                mask.toInt(),
            )
            assertEquals(expected.size, matrix.size, "尺寸不一致：$key")
            assertEquals(expected, rowsOf(matrix), "矩阵不一致：$key")
        }
    }


    @Test
    fun `longer text picks a bigger version`() {
        val small = QrCode.encode("HELLO", QrCode.Ecc.M, 0)
        val big = QrCode.encode("https://weixin.qq.com/sph/AAmuumroiu", QrCode.Ecc.M, 3)
        assertTrue(big.size > small.size, "更长的内容应该用更大的版本")
    }
}
