package dev.phoneagent.core

import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.pack.validate
import dev.phoneagent.core.run.Device
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.Outcome
import dev.phoneagent.core.run.Runner
import dev.phoneagent.core.run.UiNode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val CONTAINER_PKG = "com.wukong.container"
private const val LAUNCHER_PKG = "com.android.launcher"

private fun backUntilPack(steps: String) = Packs.parse(
    """{"schemaVersion":1,"id":"back-until-test","requires":["$CONTAINER_PKG"],"steps":$steps}""",
)

private fun uiFrame(pkg: String?, vararg nodes: UiNode) =
    Frame(packageName = pkg, tree = UiNode(children = nodes.toList()))

class BackUntilTest {
    @Test
    fun `first frame already has target text succeeds without pressing back`() {
        val settles = mutableListOf<Long>()
        val fake = FakeDevice(
            uiFrame(CONTAINER_PKG, UiNode(text = "新增分身")),
        )
        val device = object : Device by fake {
            override fun awaitSettle(timeoutMs: Long): Boolean {
                settles += timeoutMs
                return fake.awaitSettle(timeoutMs)
            }
        }
        val pack = backUntilPack(
            """[{"do":"backUntil","with":{"text":"新增分身","max":3},"timeoutMs":3000}]""",
        )

        assertEquals(emptyList(), validate(pack))
        val result = Runner(device).run(pack)
        assertTrue(result.ok, result.reason)
        assertEquals(Outcome.SUCCESS, result.steps.single().outcome)
        assertEquals(emptyList(), fake.actions)
        assertEquals(emptyList(), settles)
        assertEquals(1, fake.captures)
    }

    @Test
    fun `target text appears on second frame presses back once`() {
        val settles = mutableListOf<Long>()
        val fake = FakeDevice(
            uiFrame(CONTAINER_PKG, UiNode(text = "分身详情"), UiNode(text = "打开分身")),
            uiFrame(CONTAINER_PKG, UiNode(desc = "点击新增分身按钮")),
        )
        val device = object : Device by fake {
            override fun awaitSettle(timeoutMs: Long): Boolean {
                settles += timeoutMs
                return fake.awaitSettle(timeoutMs)
            }
        }
        val pack = backUntilPack(
            """[{"do":"backUntil","with":{"text":"新增分身","max":3},"timeoutMs":3000}]""",
        )

        assertEquals(emptyList(), validate(pack))
        val result = Runner(device).run(pack)
        assertTrue(result.ok, result.reason)
        assertEquals(Outcome.SUCCESS, result.steps.single().outcome)
        assertEquals(listOf("back"), fake.actions)
        assertEquals(listOf(3000L), settles)
        assertEquals(2, fake.captures)
    }

    @Test
    fun `target text never appears presses max times and fails`() {
        val detail = uiFrame(CONTAINER_PKG, UiNode(text = "分身详情"))

        val explicitMaxDevice = FakeDevice(detail, detail, detail, detail)
        val explicitMaxPack = backUntilPack(
            """[{"do":"backUntil","with":{"text":"新增分身","max":2},"timeoutMs":3000}]""",
        )
        assertEquals(emptyList(), validate(explicitMaxPack))
        val explicitMaxResult = Runner(explicitMaxDevice).run(explicitMaxPack)
        assertFalse(explicitMaxResult.ok)
        assertEquals(Outcome.ACTION_FAILED, explicitMaxResult.steps.single().outcome)
        assertEquals(listOf("back", "back"), explicitMaxDevice.actions)

        val defaultMaxDevice = FakeDevice(detail, detail, detail, detail, detail)
        val defaultMaxPack = backUntilPack(
            """[{"do":"backUntil","with":{"text":"新增分身"},"timeoutMs":3000}]""",
        )
        assertEquals(emptyList(), validate(defaultMaxPack))
        val defaultMaxResult = Runner(defaultMaxDevice).run(defaultMaxPack)
        assertFalse(defaultMaxResult.ok)
        assertEquals(Outcome.ACTION_FAILED, defaultMaxResult.steps.single().outcome)
        assertEquals(3, defaultMaxDevice.actions.count { it == "back" })

        val cappedMaxDevice = FakeDevice(detail, detail, detail, detail, detail, detail, detail)
        val cappedMaxPack = backUntilPack(
            """[{"do":"backUntil","with":{"text":"新增分身","max":8},"timeoutMs":3000}]""",
        )
        assertEquals(emptyList(), validate(cappedMaxPack))
        val cappedMaxResult = Runner(cappedMaxDevice).run(cappedMaxPack)
        assertFalse(cappedMaxResult.ok)
        assertEquals(Outcome.ACTION_FAILED, cappedMaxResult.steps.single().outcome)
        assertEquals(5, cappedMaxDevice.actions.count { it == "back" })
    }

    @Test
    fun `foreground package change after back stops immediately without pressing further`() {
        val fake = FakeDevice(
            uiFrame(CONTAINER_PKG, UiNode(text = "分身详情")),
            uiFrame(LAUNCHER_PKG, UiNode(text = "桌面")),
            uiFrame(CONTAINER_PKG, UiNode(text = "新增分身")),
        )
        val pack = backUntilPack(
            """[{"do":"backUntil","with":{"text":"新增分身","max":3},"timeoutMs":3000}]""",
        )

        assertEquals(emptyList(), validate(pack))
        val result = Runner(fake).run(pack)
        assertFalse(result.ok)
        assertEquals(Outcome.ACTION_FAILED, result.steps.single().outcome)
        assertEquals(listOf("back"), fake.actions)
    }

    @Test
    fun `validate rejects missing or blank with text and invalid backUntil params`() {
        val missingWith = validate(backUntilPack("""[{"do":"backUntil"}]"""))
        assertTrue(missingWith.any { "with.text" in it }, missingWith.toString())

        val missingText = validate(backUntilPack("""[{"do":"backUntil","with":{"max":3}}]"""))
        assertTrue(missingText.any { "with.text" in it }, missingText.toString())

        val blankText = validate(backUntilPack("""[{"do":"backUntil","with":{"text":"   "}}]"""))
        assertTrue(blankText.any { "with.text" in it }, blankText.toString())

        val nonStringText = validate(backUntilPack("""[{"do":"backUntil","with":{"text":123}}]"""))
        assertTrue(nonStringText.any { "with.text" in it }, nonStringText.toString())

        val badMax = validate(backUntilPack("""[{"do":"backUntil","with":{"text":"新增分身","max":0}}]"""))
        assertTrue(badMax.any { "with.max" in it }, badMax.toString())

        val unknownParam = validate(backUntilPack("""[{"do":"backUntil","with":{"text":"新增分身","extra":1}}]"""))
        assertTrue(unknownParam.any { "extra" in it }, unknownParam.toString())

        val validExample = validate(
            backUntilPack("""[{"do":"backUntil","with":{"text":"新增分身","max":3},"timeoutMs":3000,"onStuck":"ignore"}]"""),
        )
        assertEquals(emptyList(), validExample)
    }
}
