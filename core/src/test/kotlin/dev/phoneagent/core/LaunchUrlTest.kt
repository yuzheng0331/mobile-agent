package dev.phoneagent.core

import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.pack.validate
import dev.phoneagent.core.run.Device
import dev.phoneagent.core.run.Box
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.Runner
import dev.phoneagent.core.run.Target
import dev.phoneagent.core.run.UiNode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Only records what it was asked to launch; nothing else in T-011 needs a working phone. */
private class LaunchSpyDevice : Device {
    val calls = mutableListOf<Pair<String, String?>>()
    override fun capture(displayId: Int) = Frame(packageName = null, tree = null)
    override fun launch(packageName: String, url: String?): Boolean {
        calls += packageName to url
        return true
    }
    override fun press(target: Target, long: Boolean) = true
    override fun click(node: UiNode) = true
    override fun swipe(from: Box, to: Box, durationMs: Long) = true
    override fun type(target: Target, text: String) = true
    override fun setClipboard(text: String): Boolean = error("unexpected clipboard")
    override fun back() = true
    override fun awaitSettle(timeoutMs: Long) = true
    override fun nowMs() = 0L
}

class LaunchUrlTest {
    private val app = "com.ss.android.ugc.aweme"

    private fun pack(steps: String) = Packs.parse("""{"schemaVersion":1,"id":"t","requires":["$app"],"steps":$steps}""")

    @Test
    fun `launch without with sends no url`() {
        val device = LaunchSpyDevice()
        val result = Runner(device).run(pack("""[{"do":"launch","app":"$app"}]"""))
        assertTrue(result.ok)
        assertEquals(listOf<Pair<String, String?>>(app to null), device.calls)
    }

    @Test
    fun `launch with with url sends it through`() {
        val device = LaunchSpyDevice()
        val result = Runner(device).run(pack("""[{"do":"launch","app":"$app","with":{"url":"https://example.test/x"}}]"""))
        assertTrue(result.ok)
        assertEquals(listOf<Pair<String, String?>>(app to "https://example.test/x"), device.calls)
    }

    @Test
    fun `validate rejects a non-string with url`() {
        val problems = validate(pack("""[{"do":"launch","app":"$app","with":{"url":1}}]"""))
        assertTrue(problems.isNotEmpty())
    }

    @Test
    fun `validate rejects a with key other than url`() {
        val problems = validate(pack("""[{"do":"launch","app":"$app","with":{"url":"https://example.test/x","extra":"x"}}]"""))
        assertTrue(problems.isNotEmpty())
    }
}
