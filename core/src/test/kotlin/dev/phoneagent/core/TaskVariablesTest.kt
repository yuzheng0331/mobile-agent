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
