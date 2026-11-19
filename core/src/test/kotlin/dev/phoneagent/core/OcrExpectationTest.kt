package dev.phoneagent.core

import dev.phoneagent.core.ext.Builtins
import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.pack.validate
import dev.phoneagent.core.run.Box
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.Pixels
import dev.phoneagent.core.run.TextHit
import dev.phoneagent.core.run.TextRecognizer
import dev.phoneagent.core.run.UiNode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** `ocrAnyText`: like `anyText`, but reads only OCR (for trees with no text, e.g. WeChat). */
class OcrExpectationTest {
    private val reader = object : TextRecognizer {
        override fun recognize(pixels: Pixels, region: Box?) = listOf(TextHit("所有 图片", Box(0, 0, 10, 10), 0.9f))
        override fun readLine(pixels: Pixels, region: Box) = null
    }
    private fun frame() = Frame("p", null, recognizer = reader, shooter = { Pixels(100, 100, IntArray(0)) })
    private fun json(s: String) = Json.parseToJsonElement(s).jsonObject
    private fun holds(arg: String) = Builtins.registry.holds(frame(), json("""{"ocrAnyText":$arg}"""))

    private fun pack(expect: String, needs: String = "[]") = Packs.parse(
        """{"schemaVersion":1,"id":"t","requires":["com.tencent.mm"],"needs":$needs,
           "steps":[{"do":"back","expect":{"ocrAnyText":$expect}}]}""",
    )

    @Test
    fun `holds when the words is read by OCR, ignoring whitespace`() {
        assertTrue(holds(""""所有图片""""))
    }

    @Test
    fun `does not hold when OCR reads nothing matching`() {
        assertFalse(holds(""""相册""""))
    }

    @Test
    fun `an array holds when any one word is read`() {
        assertTrue(holds("""["相册", "所有图片"]"""))
        assertFalse(holds("""["相册", "通讯录"]"""))
    }

    @Test
    fun `the tree is not consulted, only OCR`() {
        // The tree has the word, but OCR reads something else: ocrAnyText must not hold.
        val node = UiNode(text = "所有图片")
        val frame = Frame("p", node, recognizer = reader, shooter = { Pixels(100, 100, IntArray(0)) })
        assertFalse(Builtins.registry.holds(frame, json("""{"ocrAnyText":"相册"}""")))
        // No recognizer at all: OCR reads nothing, even when the exact OCR text would match.
        val noOcr = Frame("p", node)
        assertFalse(Builtins.registry.holds(noOcr, json("""{"ocrAnyText":"所有图片"}""")))
    }

    @Test
    fun `validate requires ocr in needs`() {
        assertEquals(1, validate(pack(""""所有图片"""")).size)
        assertEquals(emptyList(), validate(pack(""""所有图片"""", needs = """["ocr"]""")))
    }

    /** A reader that only returns hits whose bounds lie fully inside the asked region (null: everything), like real OCR clipping. */
    private fun clipReader(hits: List<TextHit>) = object : TextRecognizer {
        override fun recognize(pixels: Pixels, region: Box?) = hits.filter { h ->
            region == null || (h.bounds.left >= region.left && h.bounds.top >= region.top && h.bounds.right <= region.right && h.bounds.bottom <= region.bottom)
        }
        override fun readLine(pixels: Pixels, region: Box) = null
    }

    @Test
    fun `an object form with region holds for a word inside that region`() {
        val hit = TextHit("命中词", Box(10, 10, 90, 40), 0.9f)
        val frame = Frame("p", null, recognizer = clipReader(listOf(hit)), shooter = { Pixels(1000, 2000, IntArray(0)) })
        assertTrue(Builtins.registry.holds(frame, json("""{"ocrAnyText":{"text":["命中词"],"region":[0,0,1,0.1]}}""")))
    }

    @Test
    fun `an object form with region does not hold for a word outside that region`() {
        val hit = TextHit("干扰词", Box(10, 1960, 90, 1990), 0.9f) // bottom of the screen, outside the region below
        val frame = Frame("p", null, recognizer = clipReader(listOf(hit)), shooter = { Pixels(1000, 2000, IntArray(0)) })
        assertFalse(Builtins.registry.holds(frame, json("""{"ocrAnyText":{"text":["干扰词"],"region":[0,0,1,0.1]}}""")))
    }

    @Test
    fun `near takes the band around the last action, like anyText`() {
        val hit = TextHit("复制", Box(10, 1950, 90, 1980), 0.9f)
        val frame = Frame("p", null, recognizer = clipReader(listOf(hit)), shooter = { Pixels(1000, 2000, IntArray(0)) })
        frame.focus = Box(0, 2000, 1000, 2050) // what the previous long-press acted on
        assertTrue(Builtins.registry.holds(frame, json("""{"ocrAnyText":{"text":["复制"],"near":0.1}}""")))
        assertFalse(Builtins.registry.holds(frame, json("""{"ocrAnyText":{"text":["复制"],"near":0.001}}"""))) // band too narrow to reach the hit
    }
}
