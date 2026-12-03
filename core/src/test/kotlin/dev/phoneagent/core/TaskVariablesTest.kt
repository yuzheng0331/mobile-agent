package dev.phoneagent.core

import dev.phoneagent.core.quota.parseQuota
import dev.phoneagent.core.site.Task
import dev.phoneagent.core.site.taskVariables
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

private fun task(name: String, linkUrl: String? = "https://example.test/x") = Task(
    id = "task-local-1", name = name, platform = "抖音", points = 10, status = "active",
    linkType = "video", linkUrl = linkUrl, deadline = null,
)

/** [taskVariables]: a site task → the pack vars under `task` (T-018). */
class TaskVariablesTest {
    @Test
    fun `an explicit comment account is preserved`() {
        val vars = taskVariables(task("评论100"), parseQuota("评论100"), commentAccount = "指定评论号")
            .getValue("task").jsonObject
        val actual = vars.getValue("commentAccount").jsonPrimitive.content
        assertEquals("指定评论号", actual)
        println("commentAccount supplied: $actual")
    }

    @Test
    fun `an omitted or null comment account becomes an empty string`() {
        val t = task("评论100")
        val quota = parseQuota(t.name)
        val omitted = taskVariables(t, quota).getValue("task").jsonObject.getValue("commentAccount").jsonPrimitive.content
        val explicitNull = taskVariables(t, quota, commentAccount = null).getValue("task").jsonObject.getValue("commentAccount").jsonPrimitive.content
        val empty = taskVariables(t, quota, commentAccount = "").getValue("task").jsonObject.getValue("commentAccount").jsonPrimitive.content
        assertEquals("", omitted)
        assertEquals("", explicitNull)
        assertEquals("", empty)
        println("commentAccount omitted=\"$omitted\", null=\"$explicitNull\", empty=\"$empty\"")
    }

    @Test
    fun `resolved app url overrides the short code without changing the web url`() {
        val link = "https://xhslink.cn/o/Ab12Cd"
        val resolved = "xhsdiscover://item/683a92e5000000002301abcd"
        val vars = taskVariables(task("", linkUrl = link), parseQuota(""), resolvedAppUrl = resolved)
            .getValue("task").jsonObject
        assertEquals(resolved, vars.getValue("appUrl").jsonPrimitive.content)
        assertEquals(link, vars.getValue("url").jsonPrimitive.content)
    }

    @Test
    fun `null resolved app url falls back to the short code`() {
        val vars = taskVariables(task("", "https://xhslink.cn/o/Ab12Cd"), parseQuota(""), resolvedAppUrl = null)
            .getValue("task").jsonObject
        assertEquals("xhsdiscover://item/Ab12Cd", vars.getValue("appUrl").jsonPrimitive.content)
    }

    @Test
    fun `xhslink short links become app deep links`() {
        listOf("cn", "com").forEach { domain ->
            val link = "https://xhslink.$domain/o/Ab12Cd"
            val vars = taskVariables(task("", linkUrl = link), parseQuota("")).getValue("task").jsonObject
            assertEquals(link, vars.getValue("url").jsonPrimitive.content)
            assertEquals("xhsdiscover://item/Ab12Cd", vars.getValue("appUrl").jsonPrimitive.content)
        }
    }

    @Test
    fun `a douyin share message uses the first url as appUrl`() {
        val link = "https://v.douyin.com/Ab12Cd/"
        val vars = taskVariables(task("", linkUrl = "打开抖音看看 $link 复制口令"), parseQuota(""))
            .getValue("task").jsonObject
        assertEquals(link, vars.getValue("url").jsonPrimitive.content)
        assertEquals(vars.getValue("url"), vars.getValue("appUrl"))
    }

    @Test
    fun `the action set only looks at which verbs appear in the task name, not their counts`() {
        val name = "赞藏各300,评论100"
        val actions = taskVariables(task(name), parseQuota(name)).getValue("task").jsonObject.getValue("actions").jsonObject
        assertEquals(true, actions.getValue("like").jsonPrimitive.boolean)
        assertEquals(true, actions.getValue("favorite").jsonPrimitive.boolean)
        assertEquals(true, actions.getValue("comment").jsonPrimitive.boolean)
        assertEquals(false, actions.getValue("follow").jsonPrimitive.boolean)
    }

    @Test
    fun `a null linkUrl becomes an empty string`() {
        val vars = taskVariables(task("赞100", linkUrl = null), parseQuota("赞100"))
        assertEquals("", vars.getValue("task").jsonObject.getValue("linkUrl").jsonPrimitive.content)
    }

    @Test
    fun `a task name with no action verb gives all four actions false`() {
        val name = "完成任务"
        val actions = taskVariables(task(name), parseQuota(name)).getValue("task").jsonObject.getValue("actions").jsonObject
        listOf("like", "favorite", "follow", "comment").forEach {
            assertEquals(false, actions.getValue(it).jsonPrimitive.boolean, it)
        }
    }
}
