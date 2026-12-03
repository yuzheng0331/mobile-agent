package dev.phoneagent.core

import dev.phoneagent.core.link.XhsShortLink
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ShortLinkTest {
    @Test
    fun `extracts the note id from a redirect location`() {
        val id = "683a92e5000000002301abcd"
        assertEquals(id, XhsShortLink.noteId("https://www.xiaohongshu.com/discovery/item/$id?app_platform=android&xsec_source=app_share&xsec_token=example%3D"))
        assertEquals(id, XhsShortLink.noteId("https://www.xiaohongshu.com/discovery/item/$id"))
    }

    @Test
    fun `missing note paths return null`() {
        listOf(null, "", "https://www.xiaohongshu.com", "https://xhslink.cn/o/Ab12Cd", "https://www.xiaohongshu.com/discovery/item/")
            .forEach { assertNull(XhsShortLink.noteId(it)) }
    }
}
