package dev.phoneagent.core

import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.pack.validate
import dev.phoneagent.core.run.Device
import dev.phoneagent.core.run.Outcome
import dev.phoneagent.core.run.Runner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private fun clipboardPack(steps: String) = Packs.parse(
    """{"schemaVersion":1,"id":"clipboard-test","requires":["test.app"],"steps":$steps}""",
)

class ClipboardActionTest {
    @Test
    fun `clipboard writes filled text without a target or capture`() {
        val written = mutableListOf<String>()
        val fake = FakeDevice()
        val device = object : Device by fake {
            override fun setClipboard(text: String): Boolean {
                written += text
                return true
            }
        }
        val pack = clipboardPack("""[
            {"let":{"value":"'world'"}},
            {"do":"clipboard","with":{"text":"hello {value}"}}
        ]""")
        assertEquals(emptyList(), validate(pack))
        val result = Runner(device).run(pack)
        assertTrue(result.ok, result.reason)
        assertEquals(Outcome.SUCCESS, result.steps.single().outcome)
        assertEquals(listOf("hello world"), written)
        assertEquals(0, fake.captures)
    }

    @Test
    fun `clipboard device failure fails the action`() {
        var calls = 0
        val device = object : Device by FakeDevice() {
            override fun setClipboard(text: String): Boolean {
                calls++
                return false
            }
        }
        val result = Runner(device).run(clipboardPack("""[{"do":"clipboard","with":{"text":"test"}}]"""))
        assertFalse(result.ok)
        assertEquals(Outcome.ACTION_FAILED, result.steps.single().outcome)
        assertEquals(1, calls)
    }

    @Test
    fun `validate rejects clipboard without text`() {
        val problems = validate(clipboardPack("""[{"do":"clipboard"}]"""))
        assertEquals(1, problems.size)
        assertTrue(problems.single().contains("clipboard needs with.text as a string"))
    }

    @Test
    fun `validate rejects clipboard with non-string text`() {
        for (text in listOf("42", "true", "null", "[]", "{}")) {
            val problems = validate(clipboardPack("""[{"do":"clipboard","with":{"text":$text}}]"""))
            assertEquals(1, problems.size, text)
            assertTrue(problems.single().contains("clipboard needs with.text as a string"), text)
        }
    }

    @Test
    fun `validate checks clipboard template variables`() {
        assertTrue(validate(clipboardPack("""[{"do":"clipboard","with":{"text":"{missing}"}}]""")).isNotEmpty())
    }
}
