package dev.phoneagent.core

import dev.phoneagent.core.ext.Builtins
import dev.phoneagent.core.run.Box
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.UiNode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * `at` 的两种单位：
 * - 缺省 dp（× density）——同一台机器的贴边偏移；
 * - `"unit":"fraction"`——0..1 的屏幕比例，**换机型不用改包**。
 *
 * 比例坐标用在自绘页面上（微信扫一扫 / 它的相册），那里没有节点可找。
 * 相册第一格的实测中心在 1080×2400 上是 (142,335) → (0.131, 0.140)。
 */
class AtUnitTest {
    private fun frame(w: Int, h: Int, density: Float) =
        Frame("com.test.app", UiNode(), width = w, height = h, density = density)

    private fun find(f: Frame, spec: String) = Builtins.registry.find(f, Json.parseToJsonElement(spec).jsonObject)

    @Test
    fun `fraction follows the screen size`() {
        val small = find(frame(1080, 2400, 3f), """{"at":{"left":0.131,"top":0.140},"unit":"fraction"}""")
        val large = find(frame(1440, 3200, 3.5f), """{"at":{"left":0.131,"top":0.140},"unit":"fraction"}""")
        assertEquals(Box(141, 336, 142, 337), small!!.bounds)
        assertEquals(Box(189, 448, 190, 449), large!!.bounds)
    }

    @Test
    fun `dp still multiplies the density`() {
        val target = find(frame(1080, 2400, 3f), """{"at":{"left":47,"top":112}}""")
        assertEquals(Box(141, 336, 142, 337), target!!.bounds)
    }

    @Test
    fun `right and bottom measure from the far edges`() {
        val target = find(frame(1080, 2400, 3f), """{"at":{"right":0.12,"bottom":0.13},"unit":"fraction"}""")
        assertEquals(Box(950, 2088, 951, 2089), target!!.bounds)
    }
}
