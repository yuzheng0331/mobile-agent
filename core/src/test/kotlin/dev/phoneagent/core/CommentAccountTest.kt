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
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CommentAccountTest {
    // 抖音评论（T-073）已改为全号自动分摊，不再依赖 task.commentAccount；此处只校验仍指定评论号的小红书包。
    private val packs = listOf("xhs-comment").map {
        Packs.parse(File("../packs/$it.json").readText())
    }

    // Run the shipped guards and switch against a synthetic, already-read account panel.
    private fun selection(pack: Pack): Pack {
        val start = pack.steps.indexOfFirst { it.cond == "task.commentAccount == ''" }
        val end = pack.steps.indexOfFirst { it.let?.containsKey("who") == true }
        assertTrue(start >= 0 && end > start, pack.id)
        assertEquals("task.commentAccount", pack.steps[end].let?.get("who"))
        // 包里“评论号 != 当前号”这个条件依赖前面读到的当前昵称（cur1/cur2），切片时要一起带上。
        val curKey = pack.steps.firstNotNullOfOrNull { step -> step.let?.keys?.firstOrNull { it.startsWith("cur") } }
        assertNotNull(curKey, "${pack.id}: 找不到当前昵称变量")
        val prefix = mutableListOf(
            Step(let = mapOf("accounts" to "lines('第一个号\n指定评论号')")),
            Step(let = mapOf(curKey to "'第一个号'")),
        )
        return pack.copy(steps = prefix + pack.steps.subList(start, end + 1))
    }

    private fun initial(account: String) = mapOf("task" to buildJsonObject { put("commentAccount", account) })

    @Test
    fun `empty account stops both packs before any switch`() {
        packs.forEach { pack ->
            val device = FakeDevice(Frame(pack.requires.first(), UiNode()))
            val selected = selection(pack)
            assertEquals(emptyList(), validate(selected), pack.id)
            val result = Runner(device, initial = initial("")).run(selected)
            val platform = if (pack.id.startsWith("xhs")) "小红书" else "抖音"
            assertEquals("未输入${platform}评论号账号名，已跳过评论", result.reason)
            assertEquals(emptyList(), device.actions)
            println("${pack.id}: empty reason=${result.reason}, actions=${device.actions}")
        }
    }

    @Test
    fun `unknown account stops both packs before any switch`() {
        packs.forEach { pack ->
            val device = FakeDevice(Frame(pack.requires.first(), UiNode()))
            val result = Runner(device, initial = initial("不存在的号")).run(selection(pack))
            // 账号可能在面板下方（collect 收不到），所以 assert 非致命；失败点落在"点不到账号行"。
            val r = result.reason.orEmpty()
            assertTrue(r.contains("不在账号列表") || r.contains("点不到账号行"), r)
            println("${pack.id}: unknown reason=${result.reason}, actions=${device.actions}")
        }
    }

    @Test
    fun `both packs switch to the explicitly named second account`() {
        packs.forEach { pack ->
            // 账号面板两行 + 切号后个人页该有的东西：小红书按 id 读昵称，抖音用「切换账号」左边的名字。
            val fake = FakeDevice(Frame(pack.requires.first(), UiNode(children = listOf(
                UiNode(text = "第一个号", clickable = true, bounds = Box(0, 0, 200, 100)),
                UiNode(text = "指定评论号", clickable = true, bounds = Box(0, 100, 200, 200)),
                UiNode(desc = "头像,指定评论号", clickable = true, bounds = Box(0, 300, 200, 360)),
                UiNode(text = "指定评论号", clickable = true, bounds = Box(210, 300, 400, 360)),
                UiNode(text = "切换账号", bounds = Box(410, 300, 600, 360)),
            ))))
            val pressed = mutableListOf<String?>()
            val device = object : Device by fake {
                override fun press(target: Target, long: Boolean): Boolean {
                    pressed += target.node?.text
                    return fake.press(target, long)
                }
            }
            val selected = selection(pack)
            // 切号那一步是“点 {task.commentAccount} 那一行”，切片里还有别的 tap，按目标文本挑。
            // 切号那一步现在包在 when 里，要递归找。
            fun flatten(steps: List<Step>): List<Step> = steps.flatMap { s ->
                listOf(s) + flatten(s.then.orEmpty()) + flatten(s.body.orEmpty())
            }
            val all = flatten(selected.steps)
            val switch = all.single {
                it.action == "tap" && it.target?.find?.toString()?.contains("{task.commentAccount}") == true
            }
        // 切号靠 timeoutMs/maxRetry 兜住“点不到行”，成功与否由后面的 read+assert 判定（见 T-028）。
        assertTrue(switch.timeoutMs >= 6000L, "切号步骤的等待太短：${switch.timeoutMs}")
        val afterSwitch = all.dropWhile { it !== switch }.drop(1)
        assertTrue(afterSwitch.any { it.action == "read" }, "切号后没有 read 校验")
        assertTrue(afterSwitch.any { it.action == "assert" }, "切号后没有 assert 校验")
            assertEquals(2, switch.maxRetry)
            val result = Runner(device, initial = initial("指定评论号")).run(selected)
            assertTrue(result.ok, result.reason)
            assertEquals(listOf<String?>("指定评论号"), pressed)
            assertEquals(listOf("tap"), fake.actions.filter { it == "tap" })
            println("${pack.id}: selected=$pressed, actions=${fake.actions}, ok=${result.ok}")
        }
    }
}
