package dev.phoneagent.core

import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.pack.validate
import dev.phoneagent.core.run.Box
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.Outcome
import dev.phoneagent.core.run.Runner
import dev.phoneagent.core.run.UiNode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val ALLOWED_PKG = "dkplugin.mnq.nmk"

private fun foreignPack(steps: String) = Packs.parse(
    """{"schemaVersion":1,"id":"foreign-app-test","requires":["$ALLOWED_PKG"],"steps":$steps}""",
)

private fun targetButton(text: String = "查看笔记") =
    UiNode(text = text, clickable = true, bounds = Box(100, 100, 400, 200))

class ForeignAppTest {
    @Test
    fun `null packageName with target present hits without WRONG_APP`() {
        val device = FakeDevice(Frame(packageName = null, tree = UiNode(children = listOf(targetButton()))))
        val pack = foreignPack(
            """[{"do":"click","target":{"intent":"查看笔记","find":[{"text":"查看笔记"}]},"timeoutMs":600}]""",
        )

        assertEquals(emptyList(), validate(pack))
        val result = Runner(device).run(pack)
        assertTrue(result.ok, result.reason)
        assertEquals(Outcome.SUCCESS, result.steps.single().outcome)
        assertEquals(listOf("click"), device.actions)
    }

    @Test
    fun `null packageName with target absent times out as MISSING not WRONG_APP`() {
        val device = FakeDevice(Frame(packageName = null, tree = UiNode(children = listOf(UiNode(text = "加载中")))))
        val pack = foreignPack(
            """[{"do":"click","target":{"intent":"查看笔记","find":[{"text":"查看笔记"}]},"timeoutMs":600}]""",
        )

        val result = Runner(device).run(pack)
        assertFalse(result.ok)
        assertEquals(Outcome.MISSING, result.steps.single().outcome)
        assertEquals(emptyList(), device.actions)
    }

    @Test
    fun `other non-null packageName returns WRONG_APP without touching target`() {
        val device = FakeDevice(Frame(packageName = "com.other.app", tree = UiNode(children = listOf(targetButton()))))
        val pack = foreignPack(
            """[{"do":"click","target":{"intent":"查看笔记","find":[{"text":"查看笔记"}]},"timeoutMs":600}]""",
        )

        val result = Runner(device).run(pack)
        assertFalse(result.ok)
        assertEquals(Outcome.WRONG_APP, result.steps.single().outcome)
        assertEquals(emptyList(), device.actions)
    }

    @Test
    fun `allowed packageName searches and hits normally`() {
        val device = FakeDevice(Frame(packageName = ALLOWED_PKG, tree = UiNode(children = listOf(targetButton()))))
        val pack = foreignPack(
            """[{"do":"click","target":{"intent":"查看笔记","find":[{"text":"查看笔记"}]},"timeoutMs":600}]""",
        )

        val result = Runner(device).run(pack)
        assertTrue(result.ok, result.reason)
        assertEquals(Outcome.SUCCESS, result.steps.single().outcome)
        assertEquals(listOf("click"), device.actions)
    }

    @Test
    fun `scrollTo treats null packageName as non-foreign and rejects foreign packageName`() {
        val scrollPack = foreignPack(
            """[{"do":"scrollTo","target":{"intent":"查看笔记","find":[{"text":"查看笔记"}]},
                "with":{"from":[540,1600],"to":[540,1150],"ms":250},"max":3,"timeoutMs":600}]""",
        )
        assertEquals(emptyList(), validate(scrollPack))

        val nullHitDevice = FakeDevice(
            Frame(packageName = null, tree = null),
            Frame(packageName = null, tree = UiNode(children = listOf(targetButton()))),
        )
        val nullHitResult = Runner(nullHitDevice).run(scrollPack)
        assertTrue(nullHitResult.ok, nullHitResult.reason)
        assertEquals(Outcome.SUCCESS, nullHitResult.steps.single().outcome)
        assertEquals(listOf("swipe"), nullHitDevice.actions)

        val nullMissingDevice = FakeDevice(Frame(packageName = null, tree = null))
        val nullMissingResult = Runner(nullMissingDevice).run(scrollPack)
        assertFalse(nullMissingResult.ok)
        assertEquals(Outcome.MISSING, nullMissingResult.steps.single().outcome)

        val foreignScrollDevice = FakeDevice(Frame(packageName = "com.other.app", tree = UiNode(children = listOf(targetButton()))))
        val foreignScrollResult = Runner(foreignScrollDevice).run(scrollPack)
        assertFalse(foreignScrollResult.ok)
        assertEquals(Outcome.WRONG_APP, foreignScrollResult.steps.single().outcome)
        assertEquals(emptyList(), foreignScrollDevice.actions)

        val minImagesPack = foreignPack(
            """[{"do":"scrollTo","target":{"minImages":1},"max":2,"timeoutMs":600}]""",
        )
        assertEquals(emptyList(), validate(minImagesPack))

        val nullMinImagesDevice = FakeDevice(
            Frame(packageName = null, tree = UiNode(children = listOf(UiNode(className = "android.widget.ImageView")))),
        )
        val nullMinImagesResult = Runner(nullMinImagesDevice).run(minImagesPack)
        assertTrue(nullMinImagesResult.ok, nullMinImagesResult.reason)
        assertEquals(Outcome.SUCCESS, nullMinImagesResult.steps.single().outcome)

        val foreignMinImagesDevice = FakeDevice(
            Frame(packageName = "com.other.app", tree = UiNode(children = listOf(UiNode(className = "android.widget.ImageView")))),
        )
        val foreignMinImagesResult = Runner(foreignMinImagesDevice).run(minImagesPack)
        assertFalse(foreignMinImagesResult.ok)
        assertEquals(Outcome.WRONG_APP, foreignMinImagesResult.steps.single().outcome)
    }
}
