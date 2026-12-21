package dev.phoneagent.core

import dev.phoneagent.core.pack.Pack
import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.pack.Step
import dev.phoneagent.core.pack.validate
import dev.phoneagent.core.run.Box
import dev.phoneagent.core.run.Device
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.Runner
import dev.phoneagent.core.run.Target
import dev.phoneagent.core.run.UiNode
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CommentAccountTest {
    // 抖音评论（T-073）已改为全号自动分摊，不再依赖 task.commentAccount；此处只校验仍指定评论号的小红书包。
    private val packs = listOf("xhs-comment").map {
        Packs.parse(File("../packs/$it.json").readText())
    }

    // Run the shipped guards and switch against a synthetic, already-read account panel.
    private fun selection(pack: Pack): Pack {
        val start = pack.steps.indexOfFirst { it.let?.containsKey("accounts") == true }
        val end = pack.steps.indexOfFirst { it.let?.containsKey("who") == true }
        assertTrue(start >= 0 && end > start, pack.id)
        assertEquals("task.commentAccount", pack.steps[end].let?.get("who"))
        assertEquals("above(lines(accRaw), '小红书号')", pack.steps[start].let?.get("accounts"))
        val prefix = listOf(
            Step(let = mapOf("accRaw" to "task.description")),
            Step(let = mapOf("cur1" to "'第一个号'")),
        )
        return pack.copy(steps = prefix + pack.steps.subList(start, end + 1) + Step(
            action = "assert", with = buildJsonObject {
                put("expr", "who == task.commentAccount")
                put("message", "进度账号必须保留复合键")
            },
        ))
    }

    private fun initial(account: String) = mapOf("task" to buildJsonObject {
        put("commentAccount", account)
        put("description", "第一个号\n小红书号 111\n指定评论号\n小红书号 222")
    })

    @Test
    fun `empty account stops before any switch`() {
        packs.forEach { pack ->
            val device = FakeDevice(Frame(pack.requires.first(), UiNode()))
            val selected = selection(pack)
            assertEquals(emptyList(), validate(selected), pack.id)
            val result = Runner(device, initial = initial("")).run(selected)
            assertEquals("未选择小红书评论号，请在下拉框选择账号", result.reason)
            assertEquals(emptyList(), device.actions)
            println("${pack.id}: empty reason=${result.reason}, actions=${device.actions}")
        }
    }

    @Test
    fun `unknown account stops before any switch`() {
        packs.forEach { pack ->
            val device = FakeDevice(Frame(pack.requires.first(), UiNode()))
            val result = Runner(device, initial = initial("不存在的号")).run(selection(pack))
            val r = result.reason.orEmpty()
            assertTrue(r.contains("不在账号列表"), r)
            assertEquals(emptyList(), device.actions)
            println("${pack.id}: unknown reason=${result.reason}, actions=${device.actions}")
        }
    }

    @Test
    fun `switch uses nickname from the composite account`() {
        packs.forEach { pack ->
            // 切号后的个人页用头像右侧昵称校验。
            val fake = FakeDevice(Frame(pack.requires.first(), UiNode(children = listOf(
                UiNode(text = "第一个号", clickable = true, bounds = Box(0, 0, 200, 100)),
                UiNode(text = "指定评论号", clickable = true, bounds = Box(0, 100, 200, 200)),
                UiNode(desc = "头像,指定评论号", clickable = true, bounds = Box(0, 300, 200, 360)),
                UiNode(text = "指定评论号", clickable = true, bounds = Box(210, 300, 400, 360)),
                UiNode(text = "切换账号", bounds = Box(410, 300, 600, 360)),
                UiNode(text = "小红书号 123456", bounds = Box(0, 420, 200, 470)),
            ))))
            val pressed = mutableListOf<String?>()
            val device = object : Device by fake {
                override fun press(target: Target, long: Boolean): Boolean {
                    pressed += target.node?.text
                    return fake.press(target, long)
                }
            }
            val selected = selection(pack)
            // 切号步骤在 when 里，递归找出以昵称定位的 tap。
            fun flatten(steps: List<Step>): List<Step> = steps.flatMap { s ->
                listOf(s) + flatten(s.then.orEmpty()) + flatten(s.body.orEmpty())
            }
            val all = flatten(selected.steps)
            val switch = all.single {
                it.action == "tap" && it.target?.find?.toString()?.contains("{targetName}") == true
            }
            // 切号靠 timeoutMs/maxRetry 兜住“点不到行”，成功与否由后面的 read+assert 判定（见 T-028）。
            assertTrue(switch.timeoutMs >= 6000L, "切号步骤的等待太短：${switch.timeoutMs}")
            val afterSwitch = all.dropWhile { it !== switch }.drop(1)
            assertTrue(afterSwitch.any { it.action == "read" }, "切号后没有 read 校验")
            assertTrue(afterSwitch.any { it.action == "assert" }, "切号后没有 assert 校验")
            assertEquals(2, switch.maxRetry)
            val result = Runner(device, initial = initial("指定评论号\n小红书号 222")).run(selected)
            assertTrue(result.ok, result.reason)
            assertEquals(listOf<String?>("指定评论号"), pressed)
            assertEquals(listOf("tap"), fake.actions.filter { it == "tap" })
            println("${pack.id}: selected=$pressed, actions=${fake.actions}, ok=${result.ok}")
        }
    }
    @Test
    fun `legacy nickname gets a clear error before switching`() {
        val pack = packs.single()
        val device = FakeDevice(Frame(pack.requires.first(), UiNode()))
        val result = Runner(device, initial = initial("指定评论号")).run(selection(pack))
        assertTrue(result.reason.orEmpty().contains("旧昵称"), result.reason)
        assertEquals(emptyList(), device.actions)
    }

    @Test
    fun `current account does not switch and keeps composite progress key`() {
        val pack = packs.single()
        val device = FakeDevice(Frame(pack.requires.first(), UiNode()))
        val result = Runner(device, initial = initial("第一个号\n小红书号 111")).run(selection(pack))
        assertTrue(result.ok, result.reason)
        assertEquals(emptyList(), device.actions)
    }

    @Test
    fun `shipped panel reader preserves nickname and account number rows`() {
        val pack = packs.single()
        val read = pack.steps.single { it.save == "accRaw" }
        val frame = Frame(pack.requires.first(), UiNode(children = listOf(
            UiNode(text = "凤", bounds = Box(0, 510, 300, 540)),
            UiNode(text = "小红书号 42047785410", bounds = Box(0, 550, 300, 580)),
            UiNode(text = "指定评论号", bounds = Box(0, 900, 300, 930)),
            UiNode(text = "小红书号 222", bounds = Box(0, 960, 300, 990)),
        )), width = 1000, height = 1000)
        val device = FakeDevice(frame)
        val selected = pack.copy(steps = listOf(read,
            pack.steps.first { it.let?.containsKey("accounts") == true },
            Step(action = "assert", with = buildJsonObject {
                put("expr", "task.commentAccount in accounts")
                put("message", "账号面板必须读到完整复合账号")
            }),
        ))
        for (account in listOf("凤\n小红书号 42047785410", "指定评论号\n小红书号 222")) {
            assertTrue(Runner(device, initial = initial(account)).run(selected).ok, account)
        }
    }

}
