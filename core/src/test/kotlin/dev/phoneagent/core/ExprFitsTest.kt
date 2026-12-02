import dev.phoneagent.core.ext.Builtins
import dev.phoneagent.core.pack.Expr
import dev.phoneagent.core.pack.eval
import dev.phoneagent.core.pack.type
import dev.phoneagent.core.run.Box
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.UiNode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** T-024: `fits(list, lo, hi)` 和 `allText` 的 `below` 锚点。文本都是合成占位，不含真实内容。 */
class ExprFitsTest {
    private fun eval(expr: String, vars: Map<String, JsonElement>) = Expr.parse(expr).eval(vars).jsonPrimitive.content

    private fun find(frame: Frame, spec: String) = Builtins.registry.find(frame, Json.parseToJsonElement(spec).jsonObject)

    @Test
    fun `fits counts lines whose length is inside the bounds`() {
        val vars = mapOf("all" to JsonArray(listOf("ab", "cde", "fghij").map(::JsonPrimitive)))
        assertEquals("2.0", eval("fits(all, 2, 3)", vars))
        assertEquals("3.0", eval("fits(all, 1, 99)", vars))
        assertEquals("0.0", eval("fits(all, 10, 20)", vars))
    }

    @Test
    fun `allText keeps only the text between the two anchors`() {
        val asked = UiNode(text = "这是提问", bounds = Box(0, 10, 200, 40))
        val answer = UiNode(text = "真好看啊", bounds = Box(0, 60, 200, 100))
        val toolbar = UiNode(text = "重新生成", bounds = Box(0, 120, 200, 160))
        val menu = UiNode(text = "底部菜单", bounds = Box(0, 200, 200, 240))
        val frame = Frame("p", UiNode(children = listOf(asked, answer, toolbar, menu)))

        val target = find(frame, """{"allText":{"after":"这是提问","before":"重新生成"}}""")
        assertEquals("真好看啊", target?.node?.text)
    }

    @Test
    fun `allText reads nothing when the anchor is absent`() {
        val only = UiNode(text = "随便什么", bounds = Box(0, 10, 200, 40))
        val frame = Frame("p", UiNode(children = listOf(only)))
        assertNull(find(frame, """{"allText":{"after":"这是提问"}}"""))
    }

    @Test
    fun `within keeps only lines whose length fits`() {
        val vars = mapOf("all" to JsonArray(listOf("短", "刚好五个字", "太长了太长了太长了太长了").map(::JsonPrimitive)))
        val out = Expr.parse("within(all, 2, 6)").eval(vars).jsonArray.map { it.jsonPrimitive.content }
        assertEquals(listOf("刚好五个字"), out)
    }

    @Test
    fun `humanize is deterministic and keeps the line count`() {
        val vars = mapOf("all" to JsonArray(listOf("今天这个真的太好看了吧我完全没想到", "想去看").map(::JsonPrimitive)))
        val a = Expr.parse("humanize(all, 7)").eval(vars).jsonArray.map { it.jsonPrimitive.content }
        val b = Expr.parse("humanize(all, 7)").eval(vars).jsonArray.map { it.jsonPrimitive.content }
        assertEquals(a, b)
        assertEquals(2, a.size)
    }
}
