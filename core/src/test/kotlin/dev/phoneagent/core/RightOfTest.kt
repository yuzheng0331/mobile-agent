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

class RightOfTest {
    private fun find(spec: String, vararg nodes: UiNode) = Builtins.registry.find(
        Frame("com.xingin.xhs", UiNode(children = nodes.toList())),
        Json.parseToJsonElement(spec).jsonObject,
    )

    @Test
    fun `desc anchor with clickable and allowBlank selects blank clickable arrow`() {
        val strayText = UiNode(text = "头像", bounds = Box(20, 100, 120, 160))
        val avatar = UiNode(desc = "头像,苍梧", bounds = Box(48, 280, 240, 440))
        val nickname = UiNode(text = "苍梧", clickable = false, bounds = Box(264, 320, 480, 390))
        val arrow = UiNode(className = "android.view.ViewGroup", clickable = true, bounds = Box(500, 330, 544, 384))
        val farther = UiNode(className = "android.view.ViewGroup", clickable = true, bounds = Box(700, 320, 780, 390))
        val above = UiNode(clickable = true, bounds = Box(500, 200, 544, 359))
        val below = UiNode(clickable = true, bounds = Box(500, 361, 544, 430))

        val spec = """{"rightOf":{"desc":"头像"},"clickable":true,"allowBlank":true}"""
        val target = find(spec, strayText, avatar, nickname, farther, above, below, arrow)
        assertEquals(arrow, target?.node)
        assertEquals(arrow.bounds, target?.bounds)

        // allowBlank defaults to false: blank ViewGroup is ignored when omitted.
        assertNull(find("""{"rightOf":{"desc":"头像"},"clickable":true}""", avatar, nickname, arrow))
    }

    @Test
    fun `object anchor supports text desc and id contains matching`() {
        val textAnchor = UiNode(text = "账号：苍梧", bounds = Box(48, 300, 240, 380))
        val idAnchor = UiNode(id = "com.xingin.xhs:id/avatar_box", bounds = Box(48, 500, 240, 580))
        val textRight = UiNode(clickable = true, bounds = Box(300, 310, 360, 370))
        val idRight = UiNode(clickable = true, bounds = Box(300, 510, 360, 570))

        assertEquals(
            textRight,
            find("""{"rightOf":{"text":"苍梧"},"clickable":true,"allowBlank":true}""", textAnchor, textRight)?.node,
        )
        assertEquals(
            idRight,
            find("""{"rightOf":{"id":"avatar"},"clickable":true,"allowBlank":true}""", idAnchor, idRight)?.node,
        )
    }

    @Test
    fun `clickable filter skips non-clickable candidates`() {
        val anchor = UiNode(desc = "头像,苍梧", bounds = Box(48, 300, 240, 380))
        val plainBlank = UiNode(clickable = false, bounds = Box(260, 310, 310, 370))
        val plainText = UiNode(text = "苍梧", clickable = false, bounds = Box(320, 310, 450, 370))
        val clickableBtn = UiNode(clickable = true, bounds = Box(500, 310, 550, 370))

        assertEquals(
            clickableBtn,
            find("""{"rightOf":{"desc":"头像"},"clickable":true,"allowBlank":true}""", anchor, plainBlank, plainText, clickableBtn)?.node,
        )
        assertEquals(
            plainBlank,
            find("""{"rightOf":{"desc":"头像"},"allowBlank":true}""", anchor, plainBlank, plainText, clickableBtn)?.node,
        )
        assertNull(
            find("""{"rightOf":{"desc":"头像"},"clickable":true,"allowBlank":true}""", anchor, plainBlank, plainText),
        )
    }

    @Test
    fun `string form behavior is unchanged`() {
        val anchor = UiNode(text = "拍摄照片", bounds = Box(20, 300, 260, 540))
        val touching = UiNode(text = "最新图片", clickable = false, bounds = Box(260, 300, 500, 540))
        val farther = UiNode(text = "更远", clickable = true, bounds = Box(520, 300, 760, 540))
        val left = UiNode(text = "左侧", bounds = Box(0, 300, 20, 540))
        val overlapping = UiNode(text = "重叠", bounds = Box(240, 300, 400, 540))
        val above = UiNode(text = "上一行", bounds = Box(260, 100, 500, 419))
        val below = UiNode(text = "下一行", bounds = Box(260, 421, 500, 650))
        val blank = UiNode(text = " ", clickable = true, bounds = Box(260, 300, 300, 540))
        val descOnly = UiNode(desc = "无文字", clickable = true, bounds = Box(260, 300, 300, 540))

        val target = find(
            """{"rightOf":"拍摄"}""",
            farther, left, overlapping, above, below, blank, descOnly, anchor, touching,
        )
        assertEquals(touching, target?.node)
        assertEquals(touching.bounds, target?.bounds)

        // String anchor also matches contained desc, same as before.
        val descAnchor = anchor.copy(text = null, desc = "点击拍摄照片")
        assertEquals(touching, find("""{"rightOf":"拍摄照片"}""", descAnchor, touching)?.node)

        assertNull(find("""{"rightOf":"拍摄照片"}""", touching))
        assertNull(find("""{"rightOf":"拍摄照片"}""", anchor, blank, descOnly))
    }

    @Test
    fun `pack validation accepts valid string and object forms and rejects bad arguments`() {
        fun errors(spec: String) = validate(Packs.parse(
            """{"schemaVersion":1,"id":"t","requires":["com.xingin.xhs"],"needs":[],
                "steps":[{"do":"tap","target":{"intent":"切号箭头","find":[$spec]}}]}""",
        ))
        assertEquals(emptyList(), errors("""{"rightOf":"拍摄照片"}"""))
        assertEquals(emptyList(), errors("""{"rightOf":{"desc":"头像"},"clickable":true,"allowBlank":true}"""))
        assertEquals(emptyList(), errors("""{"rightOf":{"text":"昵称"}}"""))
        assertEquals(emptyList(), errors("""{"rightOf":{"id":"avatar"}}"""))
        for (bad in listOf(
            """{"rightOf":""}""",
            """{"rightOf":" "}""",
            """{"rightOf":1}""",
            """{"rightOf":true}""",
            """{"rightOf":null}""",
            """{"rightOf":[]}""",
            """{"rightOf":{}}""",
            """{"rightOf":{"other":"x"}}""",
            """{"rightOf":{"desc":""}}""",
            """{"rightOf":{"desc":" "}}""",
            """{"rightOf":{"desc":1}}""",
            """{"rightOf":{"text":"a","desc":"b"}}""",
        )) {
            assertEquals(1, errors(bad).size, bad)
        }
    }

    @Test
    fun `blank true selects blank arrow over closer clickable nickname`() {
        val avatar = UiNode(desc = "头像,苍梧", bounds = Box(48, 280, 240, 440))
        val nickname = UiNode(text = "苍梧", clickable = true, bounds = Box(264, 320, 480, 390))
        val descOnly = UiNode(desc = "更多", clickable = true, bounds = Box(485, 330, 495, 384))
        val arrow = UiNode(className = "android.view.ViewGroup", clickable = true, bounds = Box(500, 330, 544, 384))

        val target = find(
            """{"rightOf":{"desc":"头像"},"clickable":true,"blank":true}""",
            avatar, nickname, descOnly, arrow,
        )
        assertEquals(arrow, target?.node)
        assertEquals(arrow.bounds, target?.bounds)
    }

    @Test
    fun `blank true returns null when no blank candidate exists`() {
        val avatar = UiNode(desc = "头像,苍梧", bounds = Box(48, 280, 240, 440))
        val nickname = UiNode(text = "苍梧", clickable = true, bounds = Box(264, 320, 480, 390))
        val descOnly = UiNode(desc = "切号", clickable = true, bounds = Box(500, 330, 544, 384))

        assertNull(
            find("""{"rightOf":{"desc":"头像"},"clickable":true,"blank":true}""", avatar, nickname, descOnly),
        )
    }

    @Test
    fun `omitting blank still selects closer clickable nickname`() {
        val avatar = UiNode(desc = "头像,苍梧", bounds = Box(48, 280, 240, 440))
        val nickname = UiNode(text = "苍梧", clickable = true, bounds = Box(264, 320, 480, 390))
        val arrow = UiNode(className = "android.view.ViewGroup", clickable = true, bounds = Box(500, 330, 544, 384))

        val target = find(
            """{"rightOf":{"desc":"头像"},"clickable":true,"allowBlank":true}""",
            avatar, nickname, arrow,
        )
        assertEquals(nickname, target?.node)
    }

    @Test
    fun `overlap true matches when vertical ranges intersect even if anchor centerY is outside`() {
        val avatar = UiNode(desc = "头像,苍梧", bounds = Box(48, 324, 240, 468))
        val arrow = UiNode(className = "android.view.ViewGroup", clickable = true, bounds = Box(500, 327, 544, 387))

        val target = find(
            """{"rightOf":{"desc":"头像"},"clickable":true,"blank":true,"overlap":true}""",
            avatar, arrow,
        )
        assertEquals(arrow, target?.node)
        assertEquals(arrow.bounds, target?.bounds)

        // Default (overlap omitted / false): anchor.centerY (396) is outside 327..387 -> MISSING.
        assertNull(
            find("""{"rightOf":{"desc":"头像"},"clickable":true,"blank":true}""", avatar, arrow),
        )
    }

    @Test
    fun `overlap true returns null when vertical ranges do not intersect`() {
        val avatar = UiNode(desc = "头像,苍梧", bounds = Box(48, 324, 240, 468))
        val above = UiNode(clickable = true, bounds = Box(500, 200, 544, 324))
        val below = UiNode(clickable = true, bounds = Box(500, 468, 544, 520))

        assertNull(
            find("""{"rightOf":{"desc":"头像"},"clickable":true,"blank":true,"overlap":true}""", avatar, above, below),
        )
    }

    @Test
    fun `class filter selects ViewGroup over closer TextView on the same row`() {
        val avatar = UiNode(desc = "头像,苍梧", bounds = Box(48, 300, 240, 440))
        val nickname = UiNode(text = "苍梧", className = "android.widget.TextView", clickable = true, bounds = Box(264, 320, 480, 390))
        val qr = UiNode(className = "android.widget.ImageView", clickable = true, bounds = Box(490, 330, 520, 384))
        val arrow = UiNode(className = "android.view.ViewGroup", clickable = true, bounds = Box(540, 330, 584, 384))

        val target = find(
            """{"rightOf":{"desc":"头像"},"clickable":true,"allowBlank":true,"class":"ViewGroup"}""",
            avatar, nickname, qr, arrow,
        )
        assertEquals(arrow, target?.node)
        assertEquals(arrow.bounds, target?.bounds)
    }

    @Test
    fun `class filter matches className suffix case-insensitively`() {
        val avatar = UiNode(desc = "头像,苍梧", bounds = Box(48, 300, 240, 440))
        val nickname = UiNode(text = "苍梧", className = "android.widget.TextView", clickable = true, bounds = Box(264, 320, 480, 390))
        val arrow = UiNode(className = "android.view.ViewGroup", clickable = true, bounds = Box(540, 330, 584, 384))

        assertEquals(
            nickname,
            find("""{"rightOf":{"desc":"头像"},"clickable":true,"class":"TextView"}""", avatar, nickname, arrow)?.node,
        )
        assertEquals(
            nickname,
            find("""{"rightOf":{"desc":"头像"},"clickable":true,"class":"textview"}""", avatar, nickname, arrow)?.node,
        )
    }

    @Test
    fun `omitting class keeps existing behavior`() {
        val avatar = UiNode(desc = "头像,苍梧", bounds = Box(48, 300, 240, 440))
        val nickname = UiNode(text = "苍梧", className = "android.widget.TextView", clickable = true, bounds = Box(264, 320, 480, 390))
        val arrow = UiNode(className = "android.view.ViewGroup", clickable = true, bounds = Box(540, 330, 584, 384))

        assertEquals(
            nickname,
            find("""{"rightOf":{"desc":"头像"},"clickable":true,"allowBlank":true}""", avatar, nickname, arrow)?.node,
        )
    }
}
