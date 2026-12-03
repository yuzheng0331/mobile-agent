package dev.phoneagent.core

import dev.phoneagent.core.ext.Builtins
import dev.phoneagent.core.run.Box
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.UiNode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * `unless` 是「界面上一旦有这些字，这条 find 就不成立」，用来防止把已做过的东西再点一次
 * （关注是 toggle，重复点等于取消关注）。多个词用 `|` 分隔，文字和描述都要查——
 * 抖音/小红书的按钮状态有时只在 `desc` 上。
 */
class UnlessTest {
    private fun frame(vararg nodes: UiNode) = Frame("com.test.app", UiNode(children = nodes.toList()))

    private fun find(frame: Frame, spec: String) = Builtins.registry.find(frame, Json.parseToJsonElement(spec).jsonObject)

    @Test
    fun `blocks when any of the words matches`() {
        val followed = frame(UiNode(text = "已关注", bounds = Box(0, 0, 100, 40)))
        assertNull(find(followed, """{"text":"关注","unless":"已关注|互相关注"}"""))
    }

    @Test
    fun `blocks when the word is only in desc`() {
        val followed = frame(UiNode(desc = "互相关注", bounds = Box(0, 0, 100, 40)))
        assertNull(find(followed, """{"text":"关注","unless":"已关注|互相关注"}"""))
    }

    @Test
    fun `matches when nothing blocks it`() {
        val notFollowed = frame(UiNode(text = "关注", bounds = Box(0, 0, 100, 40)))
        assertNotNull(find(notFollowed, """{"text":"关注","unless":"已关注|互相关注"}"""))
    }
}
