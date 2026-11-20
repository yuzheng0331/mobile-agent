package dev.phoneagent.core

import dev.phoneagent.core.ext.Builtins
import dev.phoneagent.core.run.Box
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.UiNode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** T-023: `allText`, the finder that reads every text node into one newline-joined string. All text here is synthetic filler, never a real reply or comment. */
class AllTextTest {
    private fun find(frame: Frame, spec: String) = Builtins.registry.find(frame, Json.parseToJsonElement(spec).jsonObject)

    @Test
    fun `nodes are joined top to bottom, regardless of tree order`() {
        val top100 = UiNode(text = "块A", bounds = Box(0, 100, 200, 140))
        val top200 = UiNode(text = "块B", bounds = Box(0, 200, 200, 240))
        val top50 = UiNode(text = "块C", bounds = Box(0, 50, 200, 90))
        val frame = Frame("p", UiNode(children = listOf(top100, top200, top50)))
        val target = find(frame, """{"allText":{}}""")
        assertEquals("块C\n块A\n块B", target?.node?.text)
    }

    @Test
    fun `single-character nodes are skipped as counter noise`() {
        val counter = UiNode(text = "5", bounds = Box(0, 0, 50, 50))
        val real = UiNode(text = "ab", bounds = Box(0, 60, 50, 110))
        val frame = Frame("p", UiNode(children = listOf(counter, real)))
        val target = find(frame, """{"allText":{}}""")
        assertEquals("ab", target?.node?.text)
    }

    @Test
    fun `region keeps only the nodes whose center falls inside it`() {
        val inside = UiNode(text = "里面", bounds = Box(0, 300, 200, 340))
        val outside = UiNode(text = "外面", bounds = Box(0, 0, 200, 40)) // above the region
        val frame = Frame("p", UiNode(children = listOf(inside, outside)), width = 1000, height = 1000)
        val target = find(frame, """{"allText":{"region":[0, 0.2, 1, 1]}}""")
        assertEquals("里面", target?.node?.text)
    }

    @Test
    fun `no text at all misses rather than saving an empty string`() {
        val frame = Frame("p", UiNode(children = listOf(UiNode(text = "1")))) // only noise
        assertNull(find(frame, """{"allText":{}}"""))
    }
}
