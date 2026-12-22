package dev.phoneagent.core

import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.run.Box
import dev.phoneagent.core.run.Device
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.Runner
import dev.phoneagent.core.run.Target
import dev.phoneagent.core.run.UiNode
import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class ElapsedDevice(private val shown: Frame) : Device {
    var now = 0L
    override fun capture(displayId: Int) = shown
    override fun launch(packageName: String, url: String?) = true
    override fun press(target: Target, long: Boolean) = true
    override fun click(node: UiNode) = true
    override fun swipe(from: Box, to: Box, durationMs: Long) = true
    override fun type(target: Target, text: String) = true
    override fun setClipboard(text: String) = true
    override fun back() = true
    override fun awaitSettle(timeoutMs: Long): Boolean { now += minOf(300, timeoutMs); return true }
    override fun nowMs() = now
}

/** 已关注/已点赞这类 unless 词在屏幕上时：这块本来就不该成立，不该再等到 timeout 才放弃。 */
class UnlessFastExitTest {
    @Test
    fun `already followed target is skipped without waiting the step timeout`() {
        val device = ElapsedDevice(
            Frame("com.xingin.xhs", UiNode(children = listOf(UiNode(text = "已关注", bounds = Box(0, 0, 100, 40))))),
        )
        val pack = Packs.parse(
            """{"schemaVersion":1,"id":"t","requires":["com.xingin.xhs"],"steps":[{"do":"tap","target":{"find":[{"text":"关注","exact":true,"unless":"已关注|互相关注"}]},"timeoutMs":4000,"onStuck":"ignore"}]}""",
        )
        val result = Runner(device).run(pack)
        assertTrue(device.now < 600, "waited ${'$'}{device.now}ms instead of skipping")
        assertNull(result.reason)
    }
}
