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

/** T-010: the `class` finder, matched against `UiNode.className` (full name or bare suffix), largest area on multiple hits. */
class ClassFinderTest {
    private fun find(tree: UiNode?, spec: String) =
        Builtins.registry.find(Frame("p", tree), Json.parseToJsonElement(spec).jsonObject)

    @Test
    fun `one EditText in the frame is the hit`() {
        val input = UiNode(className = "android.widget.EditText", bounds = Box(0, 100, 1080, 200))
        val tree = UiNode(children = listOf(UiNode(text = "标题"), input))
        assertEquals(input.bounds, find(tree, """{"class":"EditText"}""")?.bounds)
    }

    @Test
    fun `two EditText nodes of different size, the larger area wins`() {
        val small = UiNode(className = "android.widget.EditText", bounds = Box(0, 0, 200, 100))
        val big = UiNode(className = "android.widget.EditText", bounds = Box(0, 200, 1080, 800))
        val tree = UiNode(children = listOf(small, big))
        assertEquals(big.bounds, find(tree, """{"class":"EditText"}""")?.bounds)
    }

    @Test
    fun `no EditText in the frame is a miss, and the dry run's empty frame does not throw`() {
        val tree = UiNode(children = listOf(UiNode(className = "android.widget.TextView", text = "x")))
        assertNull(find(tree, """{"class":"EditText"}"""))
        assertNull(find(null, """{"class":"EditText"}"""))
    }

    @Test
    fun `fully qualified name and bare suffix find the same node`() {
        val input = UiNode(className = "android.widget.EditText", bounds = Box(0, 0, 500, 500))
        val tree = UiNode(children = listOf(input))
        assertEquals(find(tree, """{"class":"EditText"}""")?.bounds, find(tree, """{"class":"android.widget.EditText"}""")?.bounds)
    }
}
