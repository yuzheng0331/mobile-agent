package dev.phoneagent.core

import dev.phoneagent.core.ext.Builtins
import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.pack.validate
import dev.phoneagent.core.run.Box
import dev.phoneagent.core.run.Device
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.Outcome
import dev.phoneagent.core.run.Runner
import dev.phoneagent.core.run.UiNode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class XhsTaskTest {
    @Test
    fun `swipe converts dp using frame density and forwards duration and failure`() {
        fun pack(args: String) = Packs.parse("""{"schemaVersion":1,"id":"t","requires":["p"],"steps":[{"do":"swipe","with":$args}]}""")
        val pack = pack("""{"from":[11,21],"to":[31,81],"ms":300}""")
        val calls = mutableListOf<Triple<Box, Box, Long>>()
        var succeeds = true
        val device = object : Device by FakeDevice(Frame("p", null, density = 2.5f)) {
            override fun swipe(from: Box, to: Box, durationMs: Long): Boolean {
                calls += Triple(from, to, durationMs)
                return succeeds
            }
        }
        assertEquals(emptyList(), validate(pack))
        assertTrue(Runner(device).run(pack).ok)
        assertEquals(Triple(Box(28, 53, 29, 54), Box(78, 203, 79, 204), 300L), calls.single())
        succeeds = false
        assertEquals(Outcome.ACTION_FAILED, Runner(device).run(pack).steps.single().outcome)
        for (args in listOf(
            """{"from":[1],"to":[2,3],"ms":300}""",
            """{"from":[-1,1],"to":[2,3],"ms":300}""",
            """{"from":[1,1],"to":[2,3],"ms":0}""",
            """{"from":[1,1],"to":[2,3]}""",
        )) assertTrue(validate(pack(args)).isNotEmpty(), args)
        println("swipe: firstCall=${calls.first()}, failedOutcome=ACTION_FAILED, malformedRejected=4")
    }

    @Test
    fun `unless anywhere in the tree suppresses only that find when text is present`() {
        val spec = Json.parseToJsonElement("""{"text":"关注","unless":"已关注"}""").jsonObject
        val follow = UiNode(text = "关注", bounds = Box(1, 2, 3, 4))
        val before = Frame("p", UiNode(children = listOf(follow)))
        val after = Frame("p", UiNode(children = listOf(follow, UiNode(children = listOf(UiNode(text = "作者已关注了"))))))
        assertNotNull(Builtins.registry.find(before, spec))
        assertNull(Builtins.registry.find(after, spec))
        assertNotNull(Builtins.registry.find(after, Json.parseToJsonElement("""{"text":"关注"}""").jsonObject))
        assertNotNull(Builtins.registry.find(after, Json.parseToJsonElement("""{"text":"关注","unless":"已收藏"}""").jsonObject))
        println("unless: before=hit, after=null, withoutUnless=hit, unrelatedUnless=hit")
    }
}
