package dev.phoneagent.core

import dev.phoneagent.core.pack.Expr
import dev.phoneagent.core.pack.NUMBER
import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.pack.STRING
import dev.phoneagent.core.pack.Type
import dev.phoneagent.core.pack.eval
import dev.phoneagent.core.pack.type
import dev.phoneagent.core.pack.validate
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** T-073: 表达式乘除与抖音全号分摊评论包校验。 */
class ExprArithTest {
    @Test
    fun `3 times 4 equals 12`() {
        val expr = Expr.parse("3*4")
        assertEquals(NUMBER, expr.type(emptyMap()))
        assertEquals(JsonPrimitive(12), expr.eval(emptyMap()))
    }

    @Test
    fun `7 divided by 2 equals integer 3`() {
        val expr = Expr.parse("7/2")
        assertEquals(NUMBER, expr.type(emptyMap()))
        assertEquals(JsonPrimitive(3), expr.eval(emptyMap()))
    }

    @Test
    fun `3 times 4 plus 1 equals 13`() {
        val expr = Expr.parse("3*4+1")
        assertEquals(NUMBER, expr.type(emptyMap()))
        assertEquals(JsonPrimitive(13), expr.eval(emptyMap()))
    }

    @Test
    fun `division by zero throws expected error`() {
        val expr = Expr.parse("7/0")
        assertEquals(NUMBER, expr.type(emptyMap()))
        val err = assertFailsWith<IllegalArgumentException> { expr.eval(emptyMap()) }
        assertTrue(err.message?.contains("除数为 0") == true, "unexpected message: ${err.message}")
    }

    @Test
    fun `mul and div reject non-number operands at type check`() {
        val scope = mapOf("s" to STRING, "n" to NUMBER)
        assertTrue(runCatching { Expr.parse("s * n").type(scope) }.isFailure)
        assertTrue(runCatching { Expr.parse("n / s").type(scope) }.isFailure)
    }

    @Test
    fun `union indexOf and slice work for multi-account comment allocation`() {
        val scope = mapOf(
            "top" to Type.ListOf(STRING),
            "bottom" to Type.ListOf(STRING),
            "all" to Type.ListOf(STRING),
            "acc" to STRING,
            "per" to NUMBER,
        )
        assertEquals(Type.ListOf(STRING), Expr.parse("union(top, bottom)").type(scope))
        assertEquals(NUMBER, Expr.parse("indexOf(top, acc)").type(scope))
        assertEquals(Type.ListOf(STRING), Expr.parse("slice(all, indexOf(top, acc) * per, per)").type(scope))

        val vars = mapOf(
            "top" to JsonArray(listOf("a1", "a2", "a3").map(::JsonPrimitive)),
            "bottom" to JsonArray(listOf("a2", "a3", "a4").map(::JsonPrimitive)),
            "all" to JsonArray(listOf("c0", "c1", "c2", "c3", "c4", "c5", "c6", "c7").map(::JsonPrimitive)),
            "acc" to JsonPrimitive("a3"),
            "per" to JsonPrimitive(2),
        )
        val accounts = Expr.parse("union(top, bottom)").eval(vars).jsonArray
        assertEquals(listOf("a1", "a2", "a3", "a4"), accounts.map { it.jsonPrimitive.content })

        val slice = Expr.parse("slice(all, indexOf(accounts, acc) * per, per)")
            .eval(vars + ("accounts" to accounts)).jsonArray
        assertEquals(listOf("c4", "c5"), slice.map { it.jsonPrimitive.content })
    }

    @Test
    fun `douyin-comment pack parses validates and computes total and batch without commentAccount`() {
        val file = listOf(
            File("../packs/douyin-comment.json"),
            File("packs/douyin-comment.json"),
            File("../archive/packs/douyin-comment.json"),
            File("archive/packs/douyin-comment.json"),
        ).first { it.isFile }
        val text = file.readText()
        assertTrue("task.commentAccount" !in text, "douyin-comment should no longer depend on task.commentAccount")
        assertTrue("task.commentsPerAccount" in text, "douyin-comment must read task.commentsPerAccount")
        val pack = Packs.parse(text)
        assertTrue(pack.version.startsWith("0.3"), "包版本应以 0.3 开头，实际 ${pack.version}")
        assertEquals(emptyList(), validate(pack))

        // Verify the pack's own raw concatenation and lines() expression joins three batches cleanly.
        val rawExprText = pack.steps.firstNotNullOf { it.let?.get("raw") }
        val joined = Expr.parse(rawExprText).eval(
            mapOf(
                "raw1" to JsonPrimitive("第一条很好看呀\n第二条真不错"),
                "raw2" to JsonPrimitive("第三条挺有意思"),
                "raw3" to JsonPrimitive("第四条有点心动"),
            ),
        )
        val parsedLines = Expr.parse("lines(raw)").eval(mapOf("raw" to joined)).jsonArray
        assertEquals(
            listOf("第一条很好看呀", "第二条真不错", "第三条挺有意思", "第四条有点心动"),
            parsedLines.map { it.jsonPrimitive.content },
        )
    }
}
