package dev.phoneagent.core

import dev.phoneagent.core.run.HttpRequest
import dev.phoneagent.core.run.HttpResponse
import dev.phoneagent.core.site.Client
import dev.phoneagent.core.site.Session
import dev.phoneagent.core.site.SiteException
import dev.phoneagent.core.site.Transport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private const val BASE = "https://site.test"

/** Scripted site: [answer] replies to each request; everything sent is kept for assertions. */
private class FakeSubmitTransport(private val answer: (HttpRequest) -> HttpResponse) : Transport {
    val sent = mutableListOf<HttpRequest>()
    override fun send(request: HttpRequest): HttpResponse {
        sent += request
        return answer(request)
    }
}

private fun session() = Session("token-1", "refresh-1", "u-1", 1_700_000_000_000)

class SubmitTest {
    @Test
    fun `the request is a POST to submissions, with all four headers and the right body`() {
        val transport = FakeSubmitTransport { HttpResponse(201, """[{"id":"s-1"}]""") }
        Client(BASE, "site.test", transport, anonKey = "anon-1").submit(session(), "task-1", "u-1/tasks/task-1/proof.png")

        val request = transport.sent.single()
        assertEquals("POST", request.method)
        assertTrue(request.url.endsWith("/rest/v1/submissions"), request.url)
        assertEquals("Bearer token-1", request.headers["Authorization"])
        assertEquals("anon-1", request.headers["apikey"])
        assertEquals("application/json", request.headers["Content-Type"])
        assertEquals("return=representation", request.headers["Prefer"])

        val body = Json.parseToJsonElement(request.body!!).jsonObject
        assertEquals("task-1", body.getValue("task_id").jsonPrimitive.content)
        assertEquals("u-1", body.getValue("user_id").jsonPrimitive.content)
        assertEquals("u-1/tasks/task-1/proof.png", body.getValue("image_path").jsonPrimitive.content)
        assertEquals("manual", body.getValue("source").jsonPrimitive.content)
    }

    @Test
    fun `201 with a non-empty array succeeds with that row's id`() {
        val transport = FakeSubmitTransport { HttpResponse(201, """[{"id":"s-1"}]""") }
        val result = Client(BASE, "site.test", transport).submit(session(), "task-1", "proof.png")
        assertEquals("s-1", result.getOrThrow())
    }

    @Test
    fun `201 with an empty array fails`() {
        val transport = FakeSubmitTransport { HttpResponse(201, "[]") }
        val result = Client(BASE, "site.test", transport).submit(session(), "task-1", "proof.png")
        assertTrue(result.isFailure)
    }

    @Test
    fun `409 fails with the site's own text and keeps the status`() {
        val transport = FakeSubmitTransport { HttpResponse(409, """{"message":"duplicate"}""") }
        val result = Client(BASE, "site.test", transport).submit(session(), "task-1", "proof.png")
        assertTrue(result.isFailure)
        val error = result.exceptionOrNull() as SiteException
        assertTrue("duplicate" in error.message!!, error.message!!)
        assertEquals(409, error.status)
    }
}
