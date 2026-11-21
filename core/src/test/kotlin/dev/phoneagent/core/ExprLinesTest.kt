package dev.phoneagent.core

import dev.phoneagent.core.pack.Expr
import dev.phoneagent.core.pack.NUMBER
import dev.phoneagent.core.pack.STRING
import dev.phoneagent.core.pack.Type
import dev.phoneagent.core.pack.eval
import dev.phoneagent.core.pack.type
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** T-023: `lines(x)`, the Expr function that splits a string into a capped array of non-blank, trimmed lines. */
class ExprLinesTest {
    @Test
    fun `blank lines are dropped and each line is trimmed`() {
        val result = Expr.parse("lines(x)").eval(mapOf("x" to JsonPrimitive("a\n\n b \nc")))
        assertEquals(JsonArray(listOf("a", "b", "c").map(::JsonPrimitive)), result)
    }

    @Test
    fun `more than 200 lines is capped at the first 200`() {
        val text = (1..300).joinToString("\n") { "l$it" }
        val result = Expr.parse("lines(x)").eval(mapOf("x" to JsonPrimitive(text))) as JsonArray
        assertEquals(200, result.size)
        assertEquals(JsonPrimitive("l1"), result.first())
        assertEquals(JsonPrimitive("l200"), result.last())
    }

    @Test
    fun `size of lines types as a number, and lines of a number is rejected at load`() {
        val scope = mapOf("x" to STRING)
        assertEquals(Type.ListOf(STRING), Expr.parse("lines(x)").type(scope))
        assertEquals(NUMBER, Expr.parse("size(lines(x))").type(scope))
        assertTrue(runCatching { Expr.parse("lines(5)").type(scope) }.isFailure)
    }

    @Test
    fun `lines drops the preamble and keeps real comments`() {
        val raw = "以下是根据你的要求生成的几条评论：\n1. 真好看啊\n2. 想去看\n好的，希望你喜欢："
        val out = Expr.parse("lines(x)").eval(mapOf("x" to JsonPrimitive(raw))).jsonArray
        assertEquals(listOf("真好看啊", "想去看"), out.map { it.jsonPrimitive.content })
    }
}
