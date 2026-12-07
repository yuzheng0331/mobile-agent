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

class LeftOfTest {
    private fun find(spec: String, vararg nodes: UiNode) = Builtins.registry.find(
        Frame("com.xingin.xhs", UiNode(children = nodes.toList())),
        Json.parseToJsonElement(spec).jsonObject,
    )

    @Test
    fun `object anchor with class and blank selects rightmost blank ImageView left of anchor`() {
        val fartherAvatar = UiNode(className = "android.widget.ImageView", bounds = Box(10, 1800, 90, 1900))
        val myAvatar = UiNode(className = "android.widget.ImageView", bounds = Box(100, 1800, 200, 1900))
        val closerBlankViewGroup = UiNode(className = "android.view.ViewGroup", bounds = Box(210, 1800, 250, 1900))
        val closerIconWithDesc = UiNode(className = "android.widget.ImageView", desc = "表情", bounds = Box(255, 1800, 290, 1900))
        val closerText = UiNode(className = "android.widget.TextView", text = "说点什么", bounds = Box(295, 1800, 340, 1900))
        val prompt = UiNode(text = "留下你的想法吧", bounds = Box(350, 1810, 780, 1890))

        val byText = find(
            """{"leftOf":{"text":"留下你的想法吧"},"class":"ImageView","blank":true}""",
            fartherAvatar, myAvatar, closerBlankViewGroup, closerIconWithDesc, closerText, prompt,
        )
        assertEquals(myAvatar, byText?.node)
        assertEquals(myAvatar.bounds, byText?.bounds)

        // Case-insensitive class suffix + desc / id object anchors.
        val descPrompt = UiNode(desc = "评论输入：留下你的想法吧", bounds = Box(350, 1810, 780, 1890))
        assertEquals(
            myAvatar,
            find(
                """{"leftOf":{"desc":"留下你的想法吧"},"class":"imageview","blank":true}""",
                fartherAvatar, myAvatar, closerBlankViewGroup, closerIconWithDesc, descPrompt,
            )?.node,
        )

        val idPrompt = UiNode(id = "com.xingin.xhs:id/comment_hint", bounds = Box(350, 1810, 780, 1890))
        assertEquals(
            myAvatar,
            find(
                """{"leftOf":{"id":"comment_hint"},"class":"ImageView","blank":true}""",
                myAvatar, closerBlankViewGroup, idPrompt,
            )?.node,
        )
    }

    @Test
    fun `clickable and allowBlank mirror rightOf filtering`() {
        val anchor = UiNode(text = "留下你的想法吧", bounds = Box(400, 300, 700, 380))
        val clickableBlank = UiNode(clickable = true, bounds = Box(100, 310, 160, 370))
        val plainText = UiNode(text = "标签", clickable = false, bounds = Box(200, 310, 280, 370))
        val plainBlank = UiNode(clickable = false, bounds = Box(300, 310, 360, 370))

        assertEquals(
            clickableBlank,
            find("""{"leftOf":{"text":"留下你的想法吧"},"clickable":true,"allowBlank":true}""", anchor, clickableBlank, plainText, plainBlank)?.node,
        )
        assertEquals(
            plainBlank,
            find("""{"leftOf":{"text":"留下你的想法吧"},"allowBlank":true}""", anchor, clickableBlank, plainText, plainBlank)?.node,
        )
        assertNull(
            find("""{"leftOf":{"text":"留下你的想法吧"},"clickable":true}""", anchor, clickableBlank, plainText, plainBlank),
        )
    }

    @Test
    fun `overlap true matches when vertical ranges intersect even if anchor centerY is outside`() {
        // Anchor centerY is (1840 + 1940) / 2 = 1890, outside avatar's 1780..1860, while ranges overlap on 1840..1860.
        val avatar = UiNode(className = "android.widget.ImageView", bounds = Box(48, 1780, 160, 1860))
        val prompt = UiNode(text = "留下你的想法吧", bounds = Box(180, 1840, 720, 1940))

        val target = find(
            """{"leftOf":{"text":"留下你的想法吧"},"class":"ImageView","blank":true,"overlap":true}""",
            avatar, prompt,
        )
        assertEquals(avatar, target?.node)
        assertEquals(avatar.bounds, target?.bounds)

        // Default (overlap omitted / false) requires anchor.centerY inside candidate top..bottom.
        assertNull(
            find("""{"leftOf":{"text":"留下你的想法吧"},"class":"ImageView","blank":true}""", avatar, prompt),
        )
    }

    @Test
    fun `string anchor default behavior is unchanged`() {
        val anchor = UiNode(text = "切换账号", bounds = Box(540, 300, 636, 388))
        val touching = UiNode(text = "昵称", clickable = false, bounds = Box(408, 300, 540, 379))
        val farther = UiNode(text = "更远", clickable = true, bounds = Box(100, 300, 200, 379))
        val right = UiNode(text = "右侧", bounds = Box(636, 300, 800, 388))
        val overlapping = UiNode(text = "重叠", bounds = Box(500, 300, 550, 379))
        val above = UiNode(text = "上一行", bounds = Box(408, 200, 540, 343))
        val below = UiNode(text = "下一行", bounds = Box(408, 345, 540, 450))
        val blank = UiNode(text = " ", clickable = true, bounds = Box(500, 300, 540, 379))
        val descOnly = UiNode(desc = "无文字", clickable = true, bounds = Box(500, 300, 540, 379))

        val target = find(
            """{"leftOf":"切换"}""",
            farther, right, overlapping, above, below, blank, descOnly, anchor, touching,
        )
        assertEquals(touching, target?.node)
        assertEquals(touching.bounds, target?.bounds)

        val descAnchor = anchor.copy(text = null, desc = "点击切换账号")
        assertEquals(touching, find("""{"leftOf":"切换账号"}""", descAnchor, touching)?.node)
    }

    @Test
    fun `returns null when no matching candidate exists`() {
        val prompt = UiNode(text = "留下你的想法吧", bounds = Box(350, 1810, 780, 1890))
        val nonBlankImage = UiNode(className = "android.widget.ImageView", desc = "头像", bounds = Box(100, 1800, 200, 1900))
        val blankViewGroup = UiNode(className = "android.view.ViewGroup", bounds = Box(210, 1800, 300, 1900))
        val rightImage = UiNode(className = "android.widget.ImageView", bounds = Box(800, 1800, 900, 1900))
        val aboveTouchingEdge = UiNode(className = "android.widget.ImageView", bounds = Box(100, 1700, 200, 1810))
        val belowTouchingEdge = UiNode(className = "android.widget.ImageView", bounds = Box(100, 1890, 200, 1990))

        assertNull(
            find(
                """{"leftOf":{"text":"留下你的想法吧"},"class":"ImageView","blank":true,"overlap":true}""",
                prompt, nonBlankImage, blankViewGroup, rightImage, aboveTouchingEdge, belowTouchingEdge,
            ),
        )
        // Missing anchor also returns null.
        val validCandidate = UiNode(className = "android.widget.ImageView", bounds = Box(100, 1800, 200, 1900))
        assertNull(
            find(
                """{"leftOf":{"text":"不存在的提示"},"class":"ImageView","blank":true,"overlap":true}""",
                validCandidate, prompt,
            ),
        )
    }

    @Test
    fun `pack validation accepts valid string and object forms and rejects bad arguments`() {
        fun errors(spec: String) = validate(Packs.parse(
            """{"schemaVersion":1,"id":"t","requires":["com.xingin.xhs"],"needs":[],
                "steps":[{"do":"scrollTo","max":5,"with":{"from":[180,600],"to":[180,300],"ms":300},
                "target":{"intent":"我的头像","find":[$spec]}}]}""",
        ))
        assertEquals(emptyList(), errors("""{"leftOf":"切换账号"}"""))
        assertEquals(emptyList(), errors("""{"leftOf":{"text":"留下你的想法吧"},"class":"ImageView","blank":true,"overlap":true}"""))
        assertEquals(emptyList(), errors("""{"leftOf":{"desc":"提示"},"clickable":true,"allowBlank":true}"""))
        assertEquals(emptyList(), errors("""{"leftOf":{"id":"comment_hint"}}"""))
        for (bad in listOf(
            """{"leftOf":""}""",
            """{"leftOf":" "}""",
            """{"leftOf":1}""",
            """{"leftOf":true}""",
            """{"leftOf":null}""",
            """{"leftOf":[]}""",
            """{"leftOf":{}}""",
            """{"leftOf":{"other":"x"}}""",
            """{"leftOf":{"text":""}}""",
            """{"leftOf":{"desc":" "}}""",
            """{"leftOf":{"id":1}}""",
            """{"leftOf":{"text":"a","desc":"b"}}""",
            """{"leftOf":{"text":"a"},"class":""}""",
            """{"leftOf":{"text":"a"},"class":" "}""",
            """{"leftOf":{"text":"a"},"class":1}""",
        )) {
            assertEquals(1, errors(bad).size, bad)
        }
    }
}
