package dev.phoneagent.core

import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.pack.validate
import dev.phoneagent.core.quota.parseQuota
import dev.phoneagent.core.site.Task
import dev.phoneagent.core.site.commentsPerAccountFrom
import dev.phoneagent.core.site.taskVariables
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun task(name: String, linkUrl: String? = "https://example.test/x", description: String = "") = Task(
    id = "task-local-1", name = name, platform = "抖音", points = 10, status = "active",
    linkType = "video", linkUrl = linkUrl, deadline = null, description = description,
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

    @Test
    fun `commentsPerAccount defaults to 1 and preserves explicit count`() {
        val t = task("评论100")
        val quota = parseQuota(t.name)
        val defaultVal = taskVariables(t, quota).getValue("task").jsonObject.getValue("commentsPerAccount").jsonPrimitive.content
        val customVal = taskVariables(t, quota, commentsPerAccount = 3).getValue("task").jsonObject.getValue("commentsPerAccount").jsonPrimitive.content
        assertEquals("1", defaultVal)
        assertEquals("3", customVal)
    }

    @Test
    fun `commentsPerAccountFrom recognizes single and multi-comment phrasings and rejects out-of-range counts`() {
        assertEquals(1, commentsPerAccountFrom("""评论，一个号只评论一次，评论内容示例："一号好""投一号""一号不错""一号的效果挺棒""""))
        assertEquals(1, commentsPerAccountFrom("一个号只评一次，不要带链接"))
        assertEquals(1, commentsPerAccountFrom("(铭)30评论④限1号1评(详细要求如下)"))
        assertEquals(1, commentsPerAccountFrom("一号一评，语气自然"))
        assertEquals(3, commentsPerAccountFrom("每个号3条，内容口语化"))
        assertEquals(5, commentsPerAccountFrom("每号5条"))
        assertEquals(4, commentsPerAccountFrom("一个号发4条"))
        assertEquals(2, commentsPerAccountFrom("一个号评论2条"))
        assertEquals(6, commentsPerAccountFrom("一个号6条"))
        // 全角数字与空格归一
        assertEquals(1, commentsPerAccountFrom("限１号１评"))
        assertEquals(3, commentsPerAccountFrom("每号 ３ 条"))
        assertEquals(20, commentsPerAccountFrom("每个号２０条"))
        // 只认 1–20，超出或无规则视为解析不到
        assertNull(commentsPerAccountFrom("每个号0条"))
        assertNull(commentsPerAccountFrom("每个号21条"))
        assertNull(commentsPerAccountFrom("一个号发30条"))
        assertNull(commentsPerAccountFrom("评论30条，请夸产品好用"))
        assertNull(commentsPerAccountFrom(""))
    }

    @Test
    fun `taskVariables prefers description rule over fallback and exposes task description`() {
        val desc = """评论，一个号只评论一次，评论内容示例："一号好""投一号""""
        val t1 = task("(铭)30评论④限1号1评(详细要求如下)", description = desc)
        val v1 = taskVariables(t1, parseQuota(t1.name), commentsPerAccount = 5).getValue("task").jsonObject
        assertEquals("1", v1.getValue("commentsPerAccount").jsonPrimitive.content)
        assertEquals(desc, v1.getValue("description").jsonPrimitive.content)

        val t2 = task("评论30", description = "每个号3条，不要重复")
        val v2 = taskVariables(t2, parseQuota(t2.name), commentsPerAccount = 1).getValue("task").jsonObject
        assertEquals("3", v2.getValue("commentsPerAccount").jsonPrimitive.content)

        // description 无规则时，task.name 的限1号1评同样优先于手填兜底
        val t3 = task("(铭)30评论④限1号1评(详细要求如下)", description = "评论内容示例：一号好")
        val v3 = taskVariables(t3, parseQuota(t3.name), commentsPerAccount = 4).getValue("task").jsonObject
        assertEquals("1", v3.getValue("commentsPerAccount").jsonPrimitive.content)

        // 解析不到时用调用方传入的兜底值
        val t4 = task("评论30", description = "请发真实好评，带体验细节")
        val v4 = taskVariables(t4, parseQuota(t4.name), commentsPerAccount = 4).getValue("task").jsonObject
        assertEquals("4", v4.getValue("commentsPerAccount").jsonPrimitive.content)
    }

    @Test
    fun `douyin and xhs comment packs validate, include task description, keep anchors, and read commentsPerAccount`() {
        val dirs = listOf(File("../packs"), File("packs"), File("../archive/packs"), File("archive/packs"))
            .filter { it.isDirectory }
        listOf(
            "douyin-comment.json" to "根据下面这条抖音口令写",
            "xhs-comment.json" to "根据下面这条小红书笔记口令写",
        ).forEach { (name, anchor) ->
            val raw = dirs.map { File(it, name) }.first { it.isFile }.readText()
            val pack = Packs.parse(raw)
            assertEquals(emptyList(), validate(pack), "$name should validate cleanly")
            assertTrue("{task.description}" in raw, "$name must pass task.description to Doubao")
            val prompt = pack.steps.first {
                it.action == "type" && it.with["text"]?.jsonPrimitive?.content?.contains("{task.description}") == true
            }.with.getValue("text").jsonPrimitive.content
            val firstLine = prompt.lineSequence().first()
            assertTrue(anchor in firstLine, "$name first line must preserve after anchor: $firstLine")
            assertTrue("task.commentsPerAccount" in raw, "$name must read task.commentsPerAccount")
        }
        val xhsRaw = dirs.map { File(it, "xhs-comment.json") }.first { it.isFile }.readText()
        assertTrue("size(accounts)" !in xhsRaw, "xhs-comment.json must no longer use size(accounts) as comment count")
    }

    @Test
    fun `chinese numerals count too`() {
        assertEquals(2, commentsPerAccountFrom("评论，每个号两条"))
        assertEquals(3, commentsPerAccountFrom("每号三条评论"))
        assertEquals(2, commentsPerAccountFrom("一个号评论两次"))
        assertEquals(10, commentsPerAccountFrom("每个号十条"))
        assertEquals(20, commentsPerAccountFrom("每号二十条"))
        assertEquals(12, commentsPerAccountFrom("每号十二条"))
        // 超出 1–20 认不出，交给兜底
        assertEquals(null, commentsPerAccountFrom("每号二十一条"))
    }
}
