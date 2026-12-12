package dev.phoneagent.core

import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.pack.validate
import dev.phoneagent.core.run.Box
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.Outcome
import dev.phoneagent.core.run.Runner
import dev.phoneagent.core.run.UiNode
import dev.phoneagent.core.run.clickWithAncestorFallback
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

private const val CLICK_PKG = "com.example.container"

private fun clickFrame(vararg nodes: UiNode) = Frame(CLICK_PKG, UiNode(children = nodes.toList()))

private fun clickPack(steps: String) = Packs.parse(
    """{"schemaVersion":1,"id":"click-test","requires":["$CLICK_PKG"],"steps":$steps}""",
)

class ClickActionTest {
    @Test
    fun `click succeeds directly on matched clickable node`() {
        val button = UiNode(text = "查看笔记", clickable = true, bounds = Box(165, 1669, 915, 1780))
        val after = clickFrame(UiNode(text = "笔记正文", bounds = Box(0, 0, 1080, 2400)))
        val device = FakeDevice(clickFrame(button), after)
        val pack = clickPack(
            """[{"do":"click","target":{"intent":"查看笔记","find":[{"text":"查看笔记"}]},"expect":{"anyText":["笔记正文"]}}]""",
        )

        assertEquals(emptyList(), validate(pack))
        val result = Runner(device).run(pack)
        assertTrue(result.ok, result.reason)
        assertEquals(Outcome.SUCCESS, result.steps.single().outcome)
        assertEquals(listOf("click"), device.actions)
        assertEquals(1, device.clicked.size)
        assertSame(button, device.clicked.single())
    }

    @Test
    fun `click falls back to nearest clickable ancestor within 4 levels`() {
        val label = UiNode(text = "查看笔记", clickable = false, bounds = Box(165, 1669, 915, 1780))
        val wrapper = UiNode(id = "inner_wrapper", clickable = false, children = listOf(label))
        val nearestClickable = UiNode(id = "button_container", clickable = true, children = listOf(wrapper))
        val outerClickable = UiNode(id = "dialog_root", clickable = true, children = listOf(nearestClickable))
        val device = FakeDevice(clickFrame(outerClickable))
        val pack = clickPack(
            """[{"do":"click","target":{"intent":"查看笔记","find":[{"text":"查看笔记"}]}}]""",
        )

        val result = Runner(device).run(pack)
        assertTrue(result.ok, result.reason)
        assertEquals(Outcome.SUCCESS, result.steps.single().outcome)
        assertEquals(listOf("click"), device.actions)
        assertEquals(1, device.clicked.size)
        assertSame(nearestClickable, device.clicked.single())
    }

    @Test
    fun `click reaches clickable ancestor at exactly 4th level`() {
        val leaf = UiNode(text = "查看笔记", clickable = false, bounds = Box(165, 1669, 915, 1780))
        val level1 = UiNode(id = "l1", clickable = false, children = listOf(leaf))
        val level2 = UiNode(id = "l2", clickable = false, children = listOf(level1))
        val level3 = UiNode(id = "l3", clickable = false, children = listOf(level2))
        val level4 = UiNode(id = "l4", clickable = true, children = listOf(level3))
        val device = FakeDevice(clickFrame(level4))
        val pack = clickPack(
            """[{"do":"click","target":{"intent":"查看笔记","find":[{"text":"查看笔记"}]}}]""",
        )

        val result = Runner(device).run(pack)
        assertTrue(result.ok, result.reason)
        assertEquals(listOf("click"), device.actions)
        assertSame(level4, device.clicked.single())
    }

    @Test
    fun `click fails without throwing when entire chain is non-clickable or beyond 4 levels`() {
        val leafNoClickable = UiNode(text = "查看笔记", clickable = false, bounds = Box(165, 1669, 915, 1780))
        val noClickableDevice = FakeDevice(clickFrame(UiNode(clickable = false, children = listOf(leafNoClickable))))
        val pack = clickPack(
            """[{"do":"click","target":{"intent":"查看笔记","find":[{"text":"查看笔记"}]},"maxRetry":0}]""",
        )

        val noClickableResult = Runner(noClickableDevice).run(pack)
        assertFalse(noClickableResult.ok)
        assertEquals(Outcome.ACTION_FAILED, noClickableResult.steps.single().outcome)
        assertEquals(emptyList(), noClickableDevice.actions)
        assertEquals(emptyList(), noClickableDevice.clicked)

        // Clickable ancestor at level 5 exceeds the 4-level cap.
        val leafTooDeep = UiNode(text = "查看笔记", clickable = false, bounds = Box(165, 1669, 915, 1780))
        val level1 = UiNode(id = "l1", clickable = false, children = listOf(leafTooDeep))
        val level2 = UiNode(id = "l2", clickable = false, children = listOf(level1))
        val level3 = UiNode(id = "l3", clickable = false, children = listOf(level2))
        val level4 = UiNode(id = "l4", clickable = false, children = listOf(level3))
        val level5 = UiNode(id = "l5", clickable = true, children = listOf(level4))
        val tooDeepDevice = FakeDevice(clickFrame(level5))

        val tooDeepResult = Runner(tooDeepDevice).run(pack)
        assertFalse(tooDeepResult.ok)
        assertEquals(Outcome.ACTION_FAILED, tooDeepResult.steps.single().outcome)
        assertEquals(emptyList(), tooDeepDevice.actions)
        assertEquals(emptyList(), tooDeepDevice.clicked)
    }

    @Test
    fun `click returns false without throwing when performAction fails or throws or target has no node`() {
        val leaf = UiNode(text = "查看笔记", clickable = false, bounds = Box(165, 1669, 915, 1780))
        val clickableAncestor = UiNode(id = "btn", clickable = true, children = listOf(leaf))
        val outerClickable = UiNode(id = "outer", clickable = true, children = listOf(clickableAncestor))
        val attempted = mutableListOf<UiNode>()
        val failingDevice = FakeDevice(clickFrame(outerClickable)).apply {
            clickPerform = { candidate ->
                attempted += candidate
                false
            }
        }
        val pack = clickPack(
            """[{"do":"click","target":{"intent":"查看笔记","find":[{"text":"查看笔记"}]},"maxRetry":0,"onStuck":"skip"}]""",
        )

        val skippedResult = Runner(failingDevice).run(pack)
        assertTrue(skippedResult.ok, skippedResult.reason)
        assertEquals(1, skippedResult.skipped.size)
        assertEquals(Outcome.ACTION_FAILED, skippedResult.steps.single().outcome)
        assertEquals(listOf(leaf, clickableAncestor), attempted)
        assertEquals(emptyList(), failingDevice.actions)
        assertEquals(emptyList(), failingDevice.clicked)

        val throwingOk = clickWithAncestorFallback(
            node = "leaf",
            parentOf = { error("dead accessibility node") },
            isClickable = { true },
            performClick = { throw IllegalStateException("recycled") },
        )
        assertFalse(throwingOk)

        // Coordinate-only target (at finder has no UiNode): returns false cleanly.
        val coordDevice = FakeDevice(clickFrame())
        val coordPack = clickPack(
            """[{"do":"click","target":{"intent":"点坐标","find":[{"at":{"left":10,"top":10}}]},"maxRetry":0}]""",
        )
        val coordResult = Runner(coordDevice).run(coordPack)
        assertFalse(coordResult.ok)
        assertEquals(Outcome.ACTION_FAILED, coordResult.steps.single().outcome)
        assertEquals(emptyList(), coordDevice.actions)
    }
}
