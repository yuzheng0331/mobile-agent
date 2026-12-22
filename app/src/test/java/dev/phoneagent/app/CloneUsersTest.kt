package dev.phoneagent.app

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CloneUsersTest {
    @Test fun `shell launch refuses injection non-task packages and non-clone users`() {
        fun allowed(component: String, id: Int = 128) = CloneUsers.canStart(component, id, listOf("test.app", "dev.phoneagent.app"), listOf(128))
        assertTrue(allowed("test.app/.Main"))
        assertFalse(allowed("other.app/.Main"))
        assertFalse(allowed("dev.phoneagent.app/.AgentService"))
        assertFalse(allowed("test.app/.Main;reboot"))
        assertFalse(allowed("test.app/.Main --user 0"))
        assertFalse(allowed("test.app/.Main", 0))
        assertFalse(allowed("test.app/.Main", -1))
        assertFalse(allowed("test.app/.Main", 10))
        assertTrue(CloneUsers.validUrl("xhsdiscover://item/123"))
        assertTrue(CloneUsers.validUrl("https://example.test/note?a=1&b=2"))
        assertFalse(CloneUsers.validUrl("--user 0"))
        assertFalse(CloneUsers.validUrl("https://example.test/\nreboot"))
        assertFalse(CloneUsers.validUrl("file:///" + "x".repeat(8192)))
    }
    @Test fun `vendor hints cover brands and casing`() {
        listOf("vivo", "iQOO", "XIAOMI", "Redmi", "POCO", "OPPO", "OnePlus", "realme").forEach {
            assertEquals(999, CloneUsers.vendorId("unknown", "device $it"))
        }
        assertEquals(128, CloneUsers.vendorId("HUAWEI", ""))
        assertEquals(128, CloneUsers.vendorId("", "HONOR"))
        assertEquals(95, CloneUsers.vendorId("Samsung", ""))
        assertEquals(null, CloneUsers.vendorId("Google", "Pixel"))
    }

    @Test fun `parse pm and verbose user lists including multiline type and non-serial id`() {
        assertEquals(listOf(CloneUsers.User(0, "Owner"), CloneUsers.User(128, "应用分身")),
            CloneUsers.parse("Users:\n UserInfo{0:Owner:c13} running\n UserInfo{128:应用分身:10} serialNo=7"))
        assertEquals(listOf(CloneUsers.User(11, "Clone", "android.os.usertype.profile.CLONE")),
            CloneUsers.parse("0: id=11, name=Clone, type=android.os.usertype.profile.CLONE, flags=0"))
        assertEquals(listOf(CloneUsers.User(12, "Other", "android.os.usertype.profile.CLONE")),
            CloneUsers.parse("UserInfo{12:Other:10}\n  Type: android.os.usertype.profile.CLONE"))
        val vivo = CloneUsers.parse("0: id=0, name=Owner, type=full.SYSTEM, flags=ADMIN\n1: id=999, name=DOBULE_APP, type=profile.CLONE, flags=PROFILE")
        assertEquals("profile.CLONE", vivo.last().type)
        assertEquals(listOf(999), CloneUsers.discover("vivo", "", vivo))
        assertEquals(emptyList(), CloneUsers.discover("vivo", "", CloneUsers.parse(
            "0: id=999, name=Work, type=profile.MANAGED, flags=PROFILE")))
        assertEquals(emptyList(), CloneUsers.parse("Error: permission denied\n id=oops"))
        assertEquals(listOf(CloneUsers.User(17, "Custom", "profile.CLONE")), CloneUsers.merge(listOf(
            CloneUsers.User(17, "Custom"), CloneUsers.User(17, type = "profile.CLONE"))))
    }

    @Test fun `real clone type beats names and OEM hints and excludes work profiles`() {
        val users = listOf(CloneUsers.User(128), CloneUsers.User(19, "Dual apps"),
            CloneUsers.User(22, type = "android.os.usertype.profile.CLONE"),
            CloneUsers.User(999, "Work", "android.os.usertype.profile.MANAGED"),
            CloneUsers.User(10, "Guest"), CloneUsers.User(0, "Clone"))
        assertEquals(listOf(22, 19, 128), CloneUsers.discover("vivo", "", users))
        assertEquals(listOf(128), CloneUsers.discover("honor", "", emptyList()))
        assertEquals(emptyList(), CloneUsers.discover("honor", "", emptyList(), allowGuess = false))
        assertEquals(emptyList(), CloneUsers.discover("honor", "", listOf(CloneUsers.User(0))))
        assertEquals(listOf(999), CloneUsers.discover("unknown", "", listOf(CloneUsers.User(999))))
    }

    @Test fun `preserve enabled services and append our service idempotently`() {
        val own = "dev.phoneagent.app/dev.phoneagent.app.AgentService"
        assertEquals("other/.Service:$own", CloneUsers.accessibilityServices("other/.Service\n", own))
        assertEquals("other/.Service:$own", CloneUsers.accessibilityServices("other/.Service:$own", own))
        assertEquals(own, CloneUsers.accessibilityServices("null\n", own))
        assertEquals(own, CloneUsers.accessibilityServices("", own))
    }
}
