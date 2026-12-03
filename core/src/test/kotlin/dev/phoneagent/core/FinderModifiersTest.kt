package dev.phoneagent.core

import dev.phoneagent.core.ext.Builtins
import dev.phoneagent.core.run.Box
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.UiNode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * 找法的额外修饰：`exact`、`unless`、`clickable`。
 *
 * `clickable: true` 是为抖音作者页加的：同一屏里作者统计是「0 关注」（节点 `clickable=false`），
 * 真正的关注按钮才 `clickable=true`；只看文字会点到统计那一行。
 */
class FinderModifiersTest {
    private fun frame(vararg nodes: UiNode) = Frame("com.test.app", UiNode(children = nodes.toList()))

    private fun find(frame: Frame, spec: String) = Builtins.registry.find(frame, Json.parseToJsonElement(spec).jsonObject)

    private fun profilePage() = frame(
        UiNode(text = "9.9万", bounds = Box(60, 600, 200, 660)),
        UiNode(text = "获赞", bounds = Box(60, 670, 200, 720)),
        UiNode(text = "关注", bounds = Box(450, 680, 530, 731), clickable = false),
        UiNode(text = "2.6万", bounds = Box(560, 600, 760, 660)),
        UiNode(text = "粉丝", bounds = Box(560, 670, 760, 720)),
        UiNode(text = "关注", bounds = Box(48, 1249, 522, 1393), clickable = true, id = "yjr"),
        UiNode(text = "发私信", bounds = Box(540, 1249, 1014, 1393), clickable = true),
    )

    @Test
    fun `clickable true skips the plain statistic label`() {
        val target = find(profilePage(), """{"text":"关注","exact":true,"clickable":true}""")
        assertNotNull(target, "应当命中可点的关注按钮")
        assertEquals(Box(48, 1249, 522, 1393), target.bounds)
    }

    @Test
    fun `without the filter the statistic comes first`() {
        val target = find(profilePage(), """{"text":"关注","exact":true}""")
        assertNotNull(target)
        assertEquals(Box(450, 680, 530, 731), target.bounds)
    }

    @Test
    fun `exact ignores the followed labels`() {
        val followed = frame(
            UiNode(text = "已关注", bounds = Box(48, 1249, 522, 1393), clickable = true),
            UiNode(text = "互相关注", bounds = Box(48, 1249, 522, 1393), clickable = true),
        )
        assertNull(find(followed, """{"text":"关注","exact":true,"clickable":true}"""))
    }
}
