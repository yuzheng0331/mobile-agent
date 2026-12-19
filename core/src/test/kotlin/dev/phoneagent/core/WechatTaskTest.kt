package dev.phoneagent.core

import dev.phoneagent.core.ext.Builtins
import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.pack.Step
import dev.phoneagent.core.pack.validate
import dev.phoneagent.core.run.Box
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.Pixels
import dev.phoneagent.core.run.Runner
import dev.phoneagent.core.run.TextHit
import dev.phoneagent.core.run.TextRecognizer
import dev.phoneagent.core.run.UiNode
import dev.phoneagent.core.run.WechatTaskOutcome
import dev.phoneagent.core.run.wechatBatchSummary
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WechatTaskTest {
    private fun packsDir(): File = listOf(File("../packs"), File("packs")).first { it.isDirectory }

    private fun allSteps(steps: List<Step>): List<Step> =
        steps.flatMap { listOf(it) + allSteps(it.then.orEmpty()) + allSteps(it.body.orEmpty()) }

    private fun ocrFrame(pkg: String, hits: List<TextHit>): Frame {
        val pixels = Pixels(1080, 2400, IntArray(1080 * 2400))
        val recognizer = object : TextRecognizer {
            override fun recognize(pixels: Pixels, region: Box?): List<TextHit> =
                if (region == null) hits else hits.filter {
                    it.bounds.centerX in region.left..region.right && it.bounds.centerY in region.top..region.bottom
                }

            override fun readLine(pixels: Pixels, region: Box): TextHit? =
                recognize(pixels, region).firstOrNull()
        }
        return Frame(packageName = pkg, tree = null, recognizer = recognizer, shooter = { pixels })
    }

    @Test
    fun `merged wechat-task validates and covers switch, 3-cell qr scan, channels follow, and progress`() {
        val raw = File(packsDir(), "wechat-task.json").readText()
        val pack = Packs.parse(raw)
        assertEquals("wechat-task", pack.id)
        assertEquals(emptyList(), validate(pack), "wechat-task.json should validate cleanly")
        assertEquals(listOf("com.tencent.mm"), pack.requires)
        assertEquals(listOf("ocr", "qr"), pack.needs)

        val flat = allSteps(pack.steps)
        assertTrue(flat.any { it.action == "backUntil" })
        assertTrue(flat.none { it.action == "launch" })
        assertTrue(flat.any { it.let?.get("curId") == "'当前号'" })

        val progressSteps = flat.filter { it.action == "progressGuard" || it.action == "progressDone" }
        assertTrue(progressSteps.size >= 2)
        progressSteps.forEach { step ->
            assertEquals(JsonPrimitive("微信"), step.with["platform"])
            assertEquals(JsonPrimitive("{task.inst}"), step.with["instance"])
            assertEquals(JsonPrimitive("{curId}"), step.with["account"])
            assertEquals(JsonPrimitive("{task.id}"), step.with["task"])
        }

        // Three gallery cells tried in order and fatal assert message on 3 misses.
        assertTrue("\"left\": 0.131" in raw)
        assertTrue("\"left\": 0.381" in raw)
        assertTrue("\"left\": 0.631" in raw)
        assertTrue(flat.any {
            it.action == "assert" && it.with["message"]?.jsonPrimitive?.content == "相册里最新的三张都不是二维码"
        })

        // Channels follow uses unless 已关注.
        assertTrue(flat.any {
            it.action == "tap" && it.target?.find?.any { f -> f["ocrText"] == JsonPrimitive("关注") && f["unless"] == JsonPrimitive("已关注") } == true
        })
    }

    @Test
    fun `ocrAllText collects login ids and ignores nicknames and ui chrome`() {
        val frame = ocrFrame(
            "com.tencent.mm",
            listOf(
                TextHit("轻触头像以切换账号", Box(100, 300, 900, 360), 0.99f),
                TextHit("旧城", Box(100, 600, 300, 660), 0.99f),
                TextHit("genshinimpact19547", Box(100, 680, 500, 720), 0.99f),
                TextHit("三三来了", Box(600, 600, 800, 660), 0.99f),
                TextHit("xyf563005", Box(600, 680, 900, 720), 0.99f),
                TextHit("当前使用", Box(600, 740, 800, 790), 0.99f),
                TextHit("+6593458785", Box(100, 980, 450, 1020), 0.99f),
            ),
        )
        val spec = Json.parseToJsonElement(
            """{"ocrAllText":{"region":[0.05,0.18,0.95,0.88],"match":"^\\+?[A-Za-z0-9][A-Za-z0-9_*-]{4,}$","skip":"轻触头像|切换账号|当前使用|添加账号"}}""",
        ).jsonObject
        val target = Builtins.registry.find(frame, spec)
        assertNotNull(target)
        val collected = Builtins.collect(target.node, emptyMap()).map { it.jsonPrimitive.content }
        assertEquals(listOf("genshinimpact19547", "xyf563005", "+6593458785"), collected)
    }

    @Test
    fun `unless suppresses ocrText when ocr screen already shows blocked word`() {
        val spec = Json.parseToJsonElement("""{"ocrText":"关注","exact":true,"unless":"已关注"}""").jsonObject
        val notFollowed = ocrFrame("com.tencent.mm", listOf(TextHit("关注", Box(100, 500, 300, 560), 0.99f)))
        val followed = ocrFrame(
            "com.tencent.mm",
            listOf(
                TextHit("关注", Box(100, 500, 300, 560), 0.99f),
                TextHit("已关注", Box(400, 500, 600, 560), 0.99f),
            ),
        )
        assertNotNull(Builtins.registry.find(notFollowed, spec))
        assertNull(Builtins.registry.find(followed, spec))
    }

    @Test
    fun `backUntil detects target text via ocr on empty-tree apps`() {
        val pack = Packs.parse(
            """{"schemaVersion":1,"id":"ocr-back","requires":["com.tencent.mm"],"needs":["ocr"],"steps":[
                {"do":"backUntil","with":{"text":"所有图片","max":2},"timeoutMs":1000}
            ]}""",
        )
        assertEquals(emptyList(), validate(pack))
        val preview = ocrFrame("com.tencent.mm", listOf(TextHit("未发现二维码", Box(200, 800, 700, 860), 0.99f)))
        val album = ocrFrame("com.tencent.mm", listOf(TextHit("所有图片", Box(200, 100, 500, 160), 0.99f)))
        val device = FakeDevice(preview, album)
        val result = Runner(device).run(pack)
        assertTrue(result.ok, result.reason)
        assertEquals(listOf("back"), device.actions)
    }

    @Test
    fun `ignored read and collect bind empty defaults so choose fallback runs without crashing`() {
        val pack = Packs.parse(
            """{"schemaVersion":1,"id":"single-acc-fallback","requires":["p"],"steps":[
                {"do":"read","target":{"intent":"cur","find":[{"text":"当前号"}]},"save":"cur"},
                {"do":"collect","target":{"intent":"panel","find":[{"class":"RecyclerView"}]},"save":"panel","timeoutMs":100,"onStuck":"ignore"},
                {"let":{"accounts":"choose(size(panel) > 0, panel, lines(cur))"}},
                {"forEach":"accounts","as":"a","max":5,"body":[
                    {"do":"type","target":{"intent":"in","find":[{"class":"EditText"}]},"with":{"text":"{a}"}}
                ]}
            ]}""",
        )
        assertEquals(emptyList(), validate(pack))
        val frame = Frame(
            "p",
            UiNode(
                children = listOf(
                    UiNode(text = "当前号", bounds = Box(0, 0, 200, 60)),
                    UiNode(className = "android.widget.EditText", clickable = true, bounds = Box(0, 100, 200, 160)),
                ),
            ),
        )
        val device = FakeDevice(frame)
        val result = Runner(device).run(pack)
        assertTrue(result.ok, result.reason)
        assertEquals(listOf("当前号"), device.typed)
    }

    @Test
    fun `xhs-task and douyin-task have single-account fault tolerance while keeping post-switch assert strict`() {
        val xhsRaw = File(packsDir(), "xhs-task.json").readText()
        val xhs = Packs.parse(xhsRaw)
        assertEquals(emptyList(), validate(xhs), "xhs-task.json should validate cleanly")
        val xhsFlat = allSteps(xhs.steps)
        val xhsReadAcc = xhsFlat.single { it.action == "read" && it.save == "accRaw" }
        assertEquals("ignore", xhsReadAcc.onStuck)
        assertTrue(xhsFlat.any { it.let?.get("accounts") == "choose(size(panelAccounts) > 0, union(panelAccounts, panelAccounts), lines(who))" })
        val xhsSwitchTap = xhsFlat.single {
            it.action == "tap" && it.target?.find?.any { f -> f["text"] == JsonPrimitive("{accName}") } == true
        }
        assertEquals("ignore", xhsSwitchTap.onStuck)
        val xhsSwitchAssert = xhsFlat.single {
            it.action == "assert" && it.with["expr"] == JsonPrimitive("accName in whoOk")
        }
        assertEquals("stop", xhsSwitchAssert.onStuck)

        val dyRaw = File(packsDir(), "douyin-task.json").readText()
        val dy = Packs.parse(dyRaw)
        assertEquals(emptyList(), validate(dy), "douyin-task.json should validate cleanly")
        val dyFlat = allSteps(dy.steps)
        val dyEnumTop = dyFlat.single { it.action == "collect" && it.save == "accountsTop" }
        val dyEnumBottom = dyFlat.single { it.action == "collect" && it.save == "accountsBottom" }
        assertEquals("ignore", dyEnumTop.onStuck)
        assertEquals("ignore", dyEnumBottom.onStuck)
        assertTrue(dyFlat.any { it.let?.get("accounts") == "choose(size(panelAccounts) > 0, panelAccounts, lines(curInit))" })

        val dySwitchTaps = dyFlat.filter {
            (it.action == "tap" || it.action == "click") && (it.target?.intent == "切换账号入口" || it.target?.intent == "切到账号 {acc}")
        }
        assertTrue(dySwitchTaps.size >= 7, "expected 1 enum + 3x2 switch taps, got ${dySwitchTaps.size}")
        dySwitchTaps.forEach { assertEquals("ignore", it.onStuck, "step ${it.target?.intent} must ignore onStuck") }

        val dySwitchScrolls = dyFlat.filter {
            it.action == "scrollTo" && it.target?.intent == "滚动找到目标账号 {acc}"
        }
        assertEquals(3, dySwitchScrolls.size)
        dySwitchScrolls.forEach { assertEquals("ignore", it.onStuck) }

        val dySwitchAsserts = dyFlat.filter {
            it.action == "assert" && it.with["expr"] == JsonPrimitive("whoOk == acc")
        }
        assertEquals(3, dySwitchAsserts.size)
        dySwitchAsserts.forEach { assertEquals("stop", it.onStuck) }
    }

    @Test
    fun `strict post-switch assert still fails when ignored switch tap lands on wrong account`() {
        val pack = Packs.parse(
            """{"schemaVersion":1,"id":"strict-switch-assert","requires":["p"],"steps":[
                {"do":"tap","target":{"intent":"切换账号入口","find":[{"text":"切换账号"}]},"timeoutMs":100,"onStuck":"ignore"},
                {"do":"tap","target":{"intent":"切到账号 B","find":[{"text":"B"}]},"timeoutMs":100,"onStuck":"ignore"},
                {"do":"read","target":{"intent":"昵称","find":[{"text":"A"}]},"save":"whoAfter"},
                {"do":"assert","with":{"expr":"whoAfter == 'B'","message":"切号没生效：页面昵称是 {whoAfter}，目标是 B"}}
            ]}""",
        )
        assertEquals(emptyList(), validate(pack))
        val result = Runner(FakeDevice(Frame("p", UiNode(children = listOf(UiNode(text = "A", bounds = Box(0, 0, 100, 40))))))).run(pack)
        assertFalse(result.ok)
        assertEquals("切号没生效：页面昵称是 A，目标是 B", result.reason)
    }

    @Test
    fun `wechatBatchSummary formats single and dual instance runs`() {
        val text = wechatBatchSummary(
            outcomes = listOf(
                WechatTaskOutcome("视频号关注A", "本轮：本体 3 个号完成，分身 2 个号完成"),
                WechatTaskOutcome("视频号关注B", "本轮：本体 2 个号完成，分身 0 个号完成", listOf("分身 失败：相册里最新的三张都不是二维码")),
            ),
            includeClone = true,
        )
        val lines = text.lines()
        assertEquals("微信视频号任务：2 条（实例：本体+分身）", lines[0])
        assertEquals("  视频号关注A  ✅ 本轮：本体 3 个号完成，分身 2 个号完成", lines[1])
        assertEquals("  视频号关注B  ❌ 本轮：本体 2 个号完成，分身 0 个号完成（分身 失败：相册里最新的三张都不是二维码）", lines[2])

        val mainOnly = wechatBatchSummary(emptyList(), includeClone = false)
        assertEquals("微信视频号任务：0 条（实例：仅本体）", mainOnly)
    }
}