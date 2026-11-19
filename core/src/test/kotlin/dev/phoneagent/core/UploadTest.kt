package dev.phoneagent.core

import dev.phoneagent.core.run.HttpRequest
import dev.phoneagent.core.run.HttpResponse
import dev.phoneagent.core.site.Client
import dev.phoneagent.core.site.Session
import dev.phoneagent.core.site.Transport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val BASE = "https://realm.test"

/** Scripted site: [answer] replies to each request; everything sent is kept for assertions. */
private class FakeUploadTransport(private val answer: (HttpRequest) -> HttpResponse) : Transport {
    val sent = mutableListOf<HttpRequest>()
    override fun send(request: HttpRequest): HttpResponse {
        sent += request
        return answer(request)
    }
}

private fun session() = Session("token-1", "refresh-1", "u-1", 1_700_000_000_000)

class UploadTest {
    @Test
    fun `the multipart request carries the boundary, auth headers and both form parts in order`() {
        val transport = FakeUploadTransport { HttpResponse(200, """{"url":"https://x/y.jpg"}""") }
        Client(BASE, "realm.test", transport, anonKey = "anon-1").upload(session(), byteArrayOf(1, 2, 3), "proof-dir")

        val request = transport.sent.single()
        val contentType = request.headers.getValue("Content-Type")
        assertTrue(contentType.startsWith("multipart/form-data; boundary="), contentType)
        val boundary = contentType.substringAfter("boundary=")
        assertEquals("Bearer token-1", request.headers["Authorization"])
        assertEquals("anon-1", request.headers["apikey"])

        val text = String(request.bodyBytes!!, Charsets.ISO_8859_1)
        val filePart = text.indexOf("filename=")
        val dirPart = text.indexOf("proof-dir")
        val closing = text.indexOf("--$boundary--")
        assertTrue(filePart >= 0 && dirPart > filePart && closing > dirPart, text)
    }

    @Test
    fun `a 2xx answer with a url field succeeds with that url`() {
        val transport = FakeUploadTransport { HttpResponse(200, """{"url":"https://x/y.jpg"}""") }
        val result = Client(BASE, "realm.test", transport).upload(session(), byteArrayOf(1), "d")
        assertEquals("https://x/y.jpg", result.getOrThrow())
    }

    @Test
    fun `a 400 answer fails with the site's own text`() {
        val transport = FakeUploadTransport { HttpResponse(400, """{"msg":"too large"}""") }
        val result = Client(BASE, "realm.test", transport).upload(session(), byteArrayOf(1), "d")
        assertTrue(result.isFailure)
        assertTrue("too large" in result.exceptionOrNull()!!.message!!, result.exceptionOrNull()!!.message!!)
    }

    @Test
    fun `a 2xx answer missing url fails, never an empty string`() {
        val transport = FakeUploadTransport { HttpResponse(200, """{"ok":true}""") }
        val result = Client(BASE, "realm.test", transport).upload(session(), byteArrayOf(1), "d")
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()!!.message != "")
    }
}
