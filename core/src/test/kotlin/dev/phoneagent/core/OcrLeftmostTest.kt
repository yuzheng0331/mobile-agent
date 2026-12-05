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

class OcrLeftmostTest {
    private fun find(vararg boxes: Box) = Builtins.registry.find(
        Frame(
            packageName = "com.tencent.mm",
            tree = null,
            width = 1000,
            height = 2000,
            shooter = { Pixels(1000, 2000, IntArray(1000 * 2000)) },
            recognizer = object : TextRecognizer {
                override fun recognize(pixels: Pixels, region: Box?): List<TextHit> {
                    assertEquals(Box(100, 1700, 600, 1980), region)
                    return boxes.map { TextHit("文字", it, 0.9f) }
                }
                override fun readLine(pixels: Pixels, region: Box): TextHit? = null
            },
        ),
        Json.parseToJsonElement("""{"ocrLeftmost":{"region":[0.1,0.85,0.6,0.99]}}""").jsonObject,
    )

    @Test
    fun `selects leftmost then topmost and returns its center point`() {
        assertEquals(setOf("ocr"), Builtins.registry.finders.getValue("ocrLeftmost").needs)
        val target = find(
            Box(300, 1700, 400, 1750),
            Box(100, 1850, 200, 1900),
            Box(100, 1700, 201, 1751),
        )
        assertNotNull(target)
        assertEquals(Box(150, 1725, 151, 1726), target.bounds)
        assertNull(target.node)
    }

    @Test
    fun `empty region returns null`() {
        assertNull(find())
        assertNull(find(Box(700, 1700, 800, 1800)))
    }

    @Test
    fun `boxes crossing any region edge are excluded`() {
        val crossing = arrayOf(
            Box(99, 1750, 200, 1800),
            Box(100, 1699, 200, 1800),
            Box(100, 1750, 601, 1800),
            Box(100, 1750, 200, 1981),
        )
        assertNull(find(*crossing))
        assertEquals(Box(450, 1840, 451, 1841), find(*crossing, Box(300, 1700, 600, 1980))?.bounds)
    }
}
