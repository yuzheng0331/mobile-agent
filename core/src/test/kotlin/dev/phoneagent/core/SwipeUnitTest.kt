package dev.phoneagent.core

import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.pack.validate
import dev.phoneagent.core.run.Box
import dev.phoneagent.core.run.Device
import dev.phoneagent.core.run.Frame
import dev.phoneagent.core.run.Runner
import dev.phoneagent.core.run.UiNode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SwipeUnitTest {
    private fun pack(args: String, action: String = "swipe") = Packs.parse("""{
        "schemaVersion":1,"id":"t","requires":["p"],"steps":[{
            "do":"$action","with":$args
            ${if (action == "scrollTo") """, "target":{"intent":"avatar","find":[{"id":"avatar"}]},"max":2""" else ""}
        }]
    }""")

    @Test
    fun `fraction uses frame dimensions without density`() {
        val calls = mutableListOf<Triple<Box, Box, Long>>()
        val device = object : Device by FakeDevice(Frame("p", null, width = 1080, height = 2400, density = 3f)) {
            override fun swipe(from: Box, to: Box, durationMs: Long): Boolean {
                calls += Triple(from, to, durationMs)
                return true
            }
        }
        val pack = pack("""{"from":[0.5,0.75],"to":[0.5,0.4],"ms":400,"unit":"fraction"}""")
        assertEquals(emptyList(), validate(pack))
        assertTrue(Runner(device).run(pack).ok)
        assertEquals(Triple(Box(540, 1800, 541, 1801), Box(540, 960, 541, 961), 400L), calls.single())
    }

    @Test
    fun `default and explicit dp preserve density conversion`() {
        for (unit in listOf("", """, "unit":"dp"""")) {
            val calls = mutableListOf<Pair<Box, Box>>()
            val device = object : Device by FakeDevice(Frame("p", null, density = 3f)) {
                override fun swipe(from: Box, to: Box, durationMs: Long): Boolean {
                    calls += from to to
                    return true
                }
            }
            val pack = pack("""{"from":[180,600],"to":[180,320],"ms":400$unit}""")
            assertEquals(emptyList(), validate(pack))
            assertTrue(Runner(device).run(pack).ok)
            assertEquals(Box(540, 1800, 541, 1801) to Box(540, 960, 541, 961), calls.single())
        }
    }

    @Test
    fun `fraction validation accepts endpoints and rejects invalid coordinates and units`() {
        for (action in listOf("swipe", "scrollTo")) {
            assertEquals(emptyList(), validate(pack("""{"from":[0,1],"to":[1,0],"ms":400,"unit":"fraction"}""", action)))
            for (name in listOf("from", "to")) {
                for (point in listOf("[1.5,0.5]", "[0.5,-0.1]", "[0.5,1.5]", "[-0.1,0.5]", "[null,0.5]", "[\"0.5\",0.5]")) {
                    val from = if (name == "from") point else "[0.5,0.5]"
                    val to = if (name == "to") point else "[0.5,0.5]"
                    val errors = validate(pack("""{"from":$from,"to":$to,"ms":400,"unit":"fraction"}""", action))
                    assertTrue(errors.any { "with.$name" in it && "0..1" in it }, errors.toString())
                }
            }
            for (unit in listOf("\"px\"", "null", "1", "{}")) {
                assertTrue(validate(pack("""{"from":[0,1],"to":[1,0],"ms":400,"unit":$unit}""", action)).isNotEmpty())
            }
        }
    }

    @Test
    fun `scrollTo converts each swipe using current frame`() {
        val fake = FakeDevice(
            Frame("p", null, width = 1080, height = 2400, density = 3f),
            Frame("p", null, width = 720, height = 1600, density = 2f),
            Frame("p", UiNode(id = "avatar", bounds = Box(20, 20, 120, 120))),
        )
        val calls = mutableListOf<Triple<Box, Box, Long>>()
        val device = object : Device by fake {
            override fun swipe(from: Box, to: Box, durationMs: Long): Boolean {
                calls += Triple(from, to, durationMs)
                return fake.swipe(from, to, durationMs)
            }
        }
        val pack = pack("""{"from":[0.5,0.75],"to":[0.5,0.4],"ms":400,"unit":"fraction"}""", "scrollTo")
        assertEquals(emptyList(), validate(pack))
        val result = Runner(device).run(pack)
        assertTrue(result.ok, result.reason)
        assertEquals(2, result.steps.single().attempts)
        assertEquals(listOf(
            Triple(Box(540, 1800, 541, 1801), Box(540, 960, 541, 961), 400L),
            Triple(Box(360, 1200, 361, 1201), Box(360, 640, 361, 641), 400L),
        ), calls)
    }
}
