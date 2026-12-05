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

class OcrAtTest {
    private fun frame(vararg hits: TextHit): Frame = Frame(
        packageName = "com.tencent.mm",
        tree = null,
        width = 1000,
        height = 2000,
        density = 3f,
        shooter = { Pixels(1000, 2000, IntArray(1000 * 2000)) },
        recognizer = object : TextRecognizer {
            override fun recognize(pixels: Pixels, region: Box?) = hits.toList()
            override fun readLine(pixels: Pixels, region: Box): TextHit? = null
        },
    )

    private fun find(frame: Frame, dx: Double = -0.85, dy: Double = 0.0) =
        Builtins.registry.find(frame, Json.parseToJsonElement(
            """{"ocrAt":{"text":" 评 论 ","dx":$dx,"dy":$dy}}"""
        ).jsonObject)

    @Test
    fun `offsets the first containing match from its center in screen fractions`() {
        assertEquals(setOf("ocr"), Builtins.registry.finders.getValue("ocrAt").needs)
        for (centerY in listOf(1800, 1722)) {
            val target = find(frame(
                TextHit("更多", Box(0, 0, 100, 100), 0.9f),
                TextHit("写评 \n论", Box(880, centerY - 20, 920, centerY + 20), 0.9f),
                TextHit("评论", Box(700, 100, 800, 140), 0.9f),
            ), dy = -0.1)
            assertNotNull(target)
            assertEquals(Box(50, centerY - 200, 51, centerY - 199), target.bounds)
            assertNull(target.node)
        }
    }

    @Test
    fun `missing text returns null`() {
        assertNull(find(frame(TextHit("分享", Box(880, 1780, 920, 1820), 0.9f))))
        assertNull(find(frame()))
    }

    @Test
    fun `offsets outside any screen edge return null`() {
        val frame = frame(TextHit("评论", Box(880, 1780, 920, 1820), 0.9f))
        for ((dx, dy) in listOf(-1.0 to 0.0, 0.1 to 0.0, 0.0 to -1.0, 0.0 to 0.1)) {
            assertNull(find(frame, dx, dy), "dx=$dx, dy=$dy")
        }
    }
}
