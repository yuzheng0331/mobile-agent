package dev.phoneagent.core

import dev.phoneagent.core.ext.Builtins
import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.pack.validate
import dev.phoneagent.core.run.Box
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.UiNode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LeftOfFinderTest {
    private val nickname = UiNode(text = "昵称", bounds = Box(408, 300, 540, 379))
    private val anchor = UiNode(text = "切换账号", bounds = Box(540, 300, 636, 388))

    private fun find(vararg nodes: UiNode) = Builtins.registry.find(
        Frame("p", UiNode(children = nodes.toList())),
        Json.parseToJsonElement("""{"leftOf":"切换账号"}""").jsonObject,
    )

    @Test
    fun `nearest text left of anchor on the same row wins including touching edges`() {
        val farther = UiNode(text = "更远", bounds = Box(100, 300, 200, 379))
        val right = UiNode(text = "右侧无关", bounds = Box(636, 300, 800, 388))
        val above = UiNode(text = "上一行", bounds = Box(410, 200, 540, 299))
        val below = UiNode(text = "下一行", bounds = Box(410, 389, 540, 450))
        val overlapping = UiNode(text = "重叠", bounds = Box(500, 300, 550, 379))
        val blank = UiNode(text = " ", bounds = Box(500, 300, 540, 379))
        val descOnly = UiNode(desc = "无文字", bounds = Box(500, 300, 540, 379))
        val target = find(farther, above, below, overlapping, blank, descOnly, nickname, anchor, right)
        assertEquals(nickname, target?.node)
        assertEquals(nickname.bounds, target?.bounds)
    }

    @Test
    fun `anchor matches contained text or description`() {
        assertEquals(nickname, find(nickname, anchor.copy(text = "点击切换账号"))?.node)
        assertEquals(nickname, find(nickname, anchor.copy(text = null, desc = "点击切换账号"))?.node)
    }

    @Test
    fun `missing anchor or no candidate returns null`() {
        assertNull(find(nickname))
        assertNull(find(anchor))
        assertNull(find())
    }

    @Test
    fun `pack validation accepts only non-blank string arguments`() {
        fun errors(value: String) = validate(Packs.parse(
            """{"schemaVersion":1,"id":"t","requires":["com.ss.android.ugc.aweme"],"needs":[],
                "steps":[{"do":"read","target":{"intent":"昵称","find":[{"leftOf":$value}]}}]}""",
        ))
        assertEquals(emptyList(), errors("\"切换账号\""))
        for (value in listOf("\"\"", "\" \"", "1", "true", "null", "[]", "{}")) {
            assertEquals(1, errors(value).size, value)
        }
    }
}
