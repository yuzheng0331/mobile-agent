package dev.phoneagent.core

import dev.phoneagent.core.ext.Builtins
import dev.phoneagent.core.run.Box
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.UiNode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * 豆包回复块的读取，用真机抓到的节点做夹具（2026-12-04，vivo V2055A）：
 * 提问气泡在 y 380–843（文字里带换行），回复两行在 y 884–1085，工具条是纯图标（树里没有文字），
 * 底部输入框「发消息或按住说话」在 y 2228。
 *
 * 之前真机 MISSING，怀疑是锚点/过滤把回复排掉了；这个用例把版面钉死。
 */
class DoubaoReplyTest {
    private val prompt = "根据下面这条抖音口令写 2 条真实用户评论，每行一条。\n\n写法要求：\n口语化，像手机上手打出来的，不"

    private fun screen() = Frame(
        "com.larus.nova",
        UiNode(
            children = listOf(
                UiNode(text = "南昌百银次元中心生日应援评论", bounds = Box(343, 125, 737, 174)),
                UiNode(text = "AI 生成可能有误 注意核实", bounds = Box(378, 174, 702, 210)),
                UiNode(text = "18:20", bounds = Box(506, 295, 575, 335)),
                UiNode(text = prompt, bounds = Box(94, 380, 1049, 843)),
                UiNode(text = "展开全部", bounds = Box(94, 677, 1049, 843)),
                UiNode(text = "想去看这个大屏应援\n生日应援好用心啊", bounds = Box(31, 884, 524, 1085)),
                UiNode(text = "发消息或按住说话", bounds = Box(155, 2228, 803, 2351)),
            ),
            bounds = Box(0, 0, 1080, 2400),
        ),
    )

    private val spec = """
        {"allText":{"region":[0,0.12,1,0.9],"after":"根据下面这条抖音口令写",
         "skip":"搜索|篇资料|展开全部|AI 生成|发消息或按住说话|聊聊新话题|深度思考|对话|视频解析中|解析中|正在生成|生成中"}}
    """.trimIndent()

    @Test
    fun `finds the two reply lines under the prompt bubble`() {
        val target = Builtins.registry.find(screen(), Json.parseToJsonElement(spec).jsonObject)
        assertNotNull(target, "回复块没被找到")
        val text = target.node?.text ?: ""
        println("allText -> $text")
        assertTrue("想去看这个大屏应援" in text, text)
        assertTrue("生日应援好用心啊" in text, text)
        assertTrue("发消息或按住说话" !in text, "输入框的占位文字不该混进来")
        assertTrue("展开全部" !in text, "展开全部不该混进来")
    }
}
