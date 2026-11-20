package dev.phoneagent.core

import dev.phoneagent.core.run.HttpRequest
import dev.phoneagent.core.run.HttpResponse
import dev.phoneagent.core.site.Client
import dev.phoneagent.core.site.Session
import dev.phoneagent.core.site.SessionStore
import dev.phoneagent.core.site.SiteHttp
import dev.phoneagent.core.site.Transport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val BASE = "https://realm.test"
private const val DOMAIN = "realm.test"

/** Scripted stand-in for [Transport]: [answer] replies to each request; everything sent is kept. */
private class StubTransport(private val answer: (HttpRequest) -> HttpResponse) : Transport {
    val sent = mutableListOf<HttpRequest>()
    override fun send(request: HttpRequest): HttpResponse {
        sent += request
        return answer(request)
    }
}

/** In-memory [SessionStore]: what the real store would be on a desktop test. */
private class StubSessionStore : SessionStore {
    var saved: Session? = null
    override fun load(): Session? = saved
    override fun save(session: Session) {
        saved = session
    }
}

private fun session(accessToken: String = "token-old", userId: String = "u-1") =
    Session(accessToken, "refresh-old", userId, 1_700_000_000_000)

private fun refreshOk(accessToken: String, userId: String = "u-2") =
    HttpResponse(200, """{"access_token":"$accessToken","refresh_token":"refresh-new","expires_at":1700000100,"user":{"id":"$userId"}}""")

class SiteHttpTest {
    @Test
    fun `a normal request carries the bearer and passes the response through unchanged`() {
        val transport = StubTransport { HttpResponse(200, "ok") }
        val http = SiteHttp(Client(BASE, DOMAIN, StubTransport { error("client transport unused") }), session(), StubSessionStore(), transport)
        val response = http.send(HttpRequest("GET", "$BASE/rest/v1/tasks", emptyMap(), null))
        assertEquals(HttpResponse(200, "ok"), response)
        assertEquals("Bearer token-old", transport.sent.single().headers["Authorization"])
    }

    @Test
    fun `a 401 that refreshes retries with the new token and saves the new session`() {
        val refreshTransport = StubTransport { refreshOk("token-new") }
        val transport = StubTransport { request ->
            if (request.headers["Authorization"] == "Bearer token-old") HttpResponse(401, "") else HttpResponse(200, "retried")
        }
        val store = StubSessionStore()
        val http = SiteHttp(Client(BASE, DOMAIN, refreshTransport), session(), store, transport)
        val response = http.send(HttpRequest("GET", "$BASE/rest/v1/tasks", emptyMap(), null))
        assertEquals(HttpResponse(200, "retried"), response)
        assertEquals("Bearer token-new", transport.sent[1].headers["Authorization"])
        assertEquals("token-new", store.saved?.accessToken)
    }

    @Test
    fun `a 401 whose refresh fails returns the original 401 and never writes the store`() {
        val refreshTransport = StubTransport { HttpResponse(401, """{"msg":"刷新令牌已失效"}""") }
        val transport = StubTransport { HttpResponse(401, "原始 401") }
        val store = StubSessionStore()
        val http = SiteHttp(Client(BASE, DOMAIN, refreshTransport), session(), store, transport)
        val response = http.send(HttpRequest("GET", "$BASE/rest/v1/tasks", emptyMap(), null))
        assertEquals(HttpResponse(401, "原始 401"), response)
        assertNull(store.saved)
    }

    @Test
    fun `a 401 after the refreshed retry is not retried again`() {
        val refreshTransport = StubTransport { refreshOk("token-new") }
        val transport = StubTransport { HttpResponse(401, "still 401") }
        val http = SiteHttp(Client(BASE, DOMAIN, refreshTransport), session(), StubSessionStore(), transport)
        val response = http.send(HttpRequest("GET", "$BASE/rest/v1/tasks", emptyMap(), null))
        assertEquals(HttpResponse(401, "still 401"), response)
        assertEquals(2, transport.sent.size)
    }

    @Test
    fun `userId follows the session after a refresh`() {
        val refreshTransport = StubTransport { refreshOk("token-new", userId = "u-2") }
        val transport = StubTransport { request ->
            if (request.headers["Authorization"] == "Bearer token-old") HttpResponse(401, "") else HttpResponse(200, "ok")
        }
        val http = SiteHttp(Client(BASE, DOMAIN, refreshTransport), session(userId = "u-1"), StubSessionStore(), transport)
        assertEquals("u-1", http.userId)
        http.send(HttpRequest("GET", "$BASE/rest/v1/tasks", emptyMap(), null))
        assertEquals("u-2", http.userId)
    }
}
