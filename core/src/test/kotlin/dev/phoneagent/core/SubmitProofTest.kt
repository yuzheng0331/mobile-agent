package dev.phoneagent.core

import dev.phoneagent.core.pack.Packs
import dev.phoneagent.core.pack.validate
import dev.phoneagent.core.run.Outcome
import dev.phoneagent.core.run.Proof
import dev.phoneagent.core.run.Runner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Scripted stand-in for [Proof]: [result] is what [submit] returns; [seen] records the taskId it was called with. */
private class ScriptedProof(private val result: Result<String>) : Proof {
    var seen: String? = null
    override fun submit(taskId: String): Result<String> {
        seen = taskId
        return result
    }
}

private fun pack(with: String) =
    Packs.parse("""{"schemaVersion":1,"id":"t","requires":["$QQ"],"steps":[{"do":"submitProof","with":$with}]}""")

class SubmitProofTest {
    @Test
    fun `a successful submit passes the step's taskId to Proof`() {
        val proof = ScriptedProof(Result.success("sub-1"))
        val result = Runner(FakeDevice(), proof = proof).run(pack("""{"taskId":"t-1"}"""))
        assertTrue(result.ok)
        assertEquals(Outcome.SUCCESS, result.steps.single().outcome)
        assertEquals("t-1", proof.seen)
    }

    @Test
    fun `no Proof fails the step with a reason naming the missing capability`() {
        val result = Runner(FakeDevice()).run(pack("""{"taskId":"t-1"}"""))
        assertEquals(Outcome.ACTION_FAILED, result.steps.single().outcome)
        assertTrue(result.reason!!.contains("交卷能力"))
    }

    @Test
    fun `a failed submit fails the step with the site's reason`() {
        val proof = ScriptedProof(Result.failure(RuntimeException("网站繁忙，请稍后再试")))
        val result = Runner(FakeDevice(), proof = proof).run(pack("""{"taskId":"t-1"}"""))
        assertEquals(Outcome.ACTION_FAILED, result.steps.single().outcome)
        assertTrue(result.reason!!.contains("网站繁忙，请稍后再试"))
    }

    @Test
    fun `validate rejects a missing, non-string or extra with key`() {
        assertTrue(validate(pack("{}")).any { "taskId" in it })
        assertTrue(validate(pack("""{"taskId":1}""")).any { "taskId" in it })
        assertTrue(validate(pack("""{"taskId":"t-1","extra":"x"}""")).any { "extra" in it })
    }
}
