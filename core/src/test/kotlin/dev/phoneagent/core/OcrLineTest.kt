package dev.phoneagent.core

import dev.phoneagent.core.ext.Builtins
import dev.phoneagent.core.run.Box
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.Pixels
import dev.phoneagent.core.run.TextHit
import dev.phoneagent.core.run.TextRecognizer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * `ocrLine`：读出「某块区域里是什么字」。
 *
 * 微信的无障碍树是空的，昵称、账号、切换结果只能靠 OCR 读；`ocrText` 只能回答“有没有这段字”，
 * 读不出“这里是什么”，所以切号后的昵称校验需要这个找法。
 */
class OcrLineTest {
    /** 假装识别器：任何区域都返回固定的一行字。 */
    private class FakeRec(val text: String) : TextRecognizer {
        override fun recognize(pixels: Pixels, region: Box?): List<TextHit> = emptyList()
        override fun readLine(pixels: Pixels, region: Box): TextHit? = TextHit(text, region, 0.9f)
    }

    private fun frame(text: String?): Frame {
        val pixels = Pixels(1080, 2400, IntArray(1080 * 2400))
        return Frame(
            packageName = "com.tencent.mm",
            tree = dev.phoneagent.core.run.UiNode(),
            recognizer = text?.let { FakeRec(it) },
            shooter = { pixels },
            width = 1080,
            height = 2400,
            density = 3f,
        )
    }

    private fun find(f: Frame, spec: String) = Builtins.registry.find(f, Json.parseToJsonElement(spec).jsonObject)

    @Test
    fun `reads the text inside the region`() {
        val target = find(frame("爱茵茵"), """{"ocrLine":{"region":[0.2,0.1,0.8,0.2]}}""")
        assertNotNull(target)
        assertEquals("爱茵茵", target.node?.text)
        // 区域按比例换算成像素：(216,240)-(864,480)
        assertEquals(Box(216, 240, 864, 480), target.bounds)
    }

    @Test
    fun `blank text is a miss`() {
        assertNull(find(frame("   "), """{"ocrLine":{"region":[0.2,0.1,0.8,0.2]}}"""))
    }

    @Test
    fun `no recognizer is a miss`() {
        assertNull(find(frame(null), """{"ocrLine":{"region":[0.2,0.1,0.8,0.2]}}"""))
    }
}
