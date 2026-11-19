package dev.phoneagent.core

import dev.phoneagent.core.ext.Builtins
import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.pack.validate
import dev.phoneagent.core.run.Frame
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

/** `at`: a dp-from-edge point, for trees with no usable bounds (WeChat's scan page, album preview). */
class AtFinderTest {
    private fun find(frame: Frame, spec: String) =
        Builtins.registry.find(frame, Json.parseToJsonElement(spec).jsonObject)!!.bounds

    private fun pack(find: String) = Packs.parse(
        """{"schemaVersion":1,"id":"t","requires":["com.tencent.mobileqq"],"needs":[],
           "steps":[{"do":"tap","target":{"intent":"x","find":[$find]}}]}""",
    )

    @Test
    fun `right and bottom are measured from the far edge, left and top from the near one`() {
        val frame = Frame("p", null, width = 1080, height = 2400, density = 3f)
        val fromFar = find(frame, """{"at":{"right":38,"bottom":140}}""")
        assertEquals(1080 - 114, fromFar.left) // round(38 * 3)
        assertEquals(2400 - 420, fromFar.top) // round(140 * 3)
        val fromNear = find(frame, """{"at":{"left":132,"top":122}}""")
        assertEquals(396, fromNear.left) // round(132 * 3)
        assertEquals(366, fromNear.top) // round(122 * 3)
    }

    @Test
    fun `the same dp offsets land on different pixels at another size and density`() {
        val frame = Frame("p", null, width = 1440, height = 3200, density = 3.5f)
        val box = find(frame, """{"at":{"right":38,"bottom":140}}""")
        assertEquals(1440 - 133, box.left) // round(38 * 3.5)
        assertEquals(3200 - 490, box.top) // round(140 * 3.5)
    }

    @Test
    fun `validate passes a well-formed at`() {
        assertEquals(emptyList(), validate(pack("""{"at":{"right":38,"bottom":140}}""")))
        assertEquals(emptyList(), validate(pack("""{"at":{"left":132,"top":122}}""")))
    }

    @Test
    fun `validate rejects a missing horizontal or vertical edge`() {
        assertEquals(1, validate(pack("""{"at":{"right":38}}""")).size)
        assertEquals(1, validate(pack("""{"at":{"bottom":140}}""")).size)
    }

    @Test
    fun `validate rejects both edges of the same axis given at once`() {
        assertEquals(1, validate(pack("""{"at":{"left":10,"right":10,"top":5}}""")).size)
        assertEquals(1, validate(pack("""{"at":{"left":10,"top":5,"bottom":5}}""")).size)
    }

    @Test
    fun `validate rejects a negative offset`() {
        assertEquals(1, validate(pack("""{"at":{"left":-10,"top":5}}""")).size)
    }

    @Test
    fun `validate rejects an offset that lands off-screen once converted`() {
        // 1000dp * the default 3x density is well past a 1080px-wide frame.
        assertEquals(1, validate(pack("""{"at":{"right":1000,"bottom":5}}""")).size)
    }

    @Test
    fun `fallback is tried in order, skipping candidates that land off-screen`() {
        val frame = Frame("p", null, width = 200, height = 200, density = 1f)
        // Main (right:300) is off-screen (x = -100); so is the first fallback (right:250, x = -50);
        // the second fallback (right:150, x = 50) lands on screen and is used.
        val box = find(frame, """{"at":{"right":300,"top":10},"fallback":[[-50,0],[-150,0]]}""")
        assertEquals(50, box.left)
        assertEquals(10, box.top)
    }

    @Test
    fun `fallback is used only when the main point misses`() {
        val frame = Frame("p", null, width = 1080, height = 2400, density = 3f)
        val box = find(frame, """{"at":{"right":38,"bottom":140},"fallback":[[1000,1000]]}""")
        assertEquals(1080 - 114, box.left) // the main point, unchanged
    }

    @Test
    fun `validate rejects an empty fallback list`() {
        assertEquals(1, validate(pack("""{"at":{"right":38,"bottom":140},"fallback":[]}""")).size)
    }

    @Test
    fun `validate passes a well-formed fallback`() {
        assertEquals(emptyList(), validate(pack("""{"at":{"right":38,"bottom":140},"fallback":[[38,160],[58,140]]}""")))
    }
}
