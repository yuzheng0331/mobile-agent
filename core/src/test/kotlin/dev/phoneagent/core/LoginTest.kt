package dev.phoneagent.core

import dev.phoneagent.core.run.HttpRequest
import dev.phoneagent.core.run.HttpResponse
import dev.phoneagent.core.site.Client
import dev.phoneagent.core.site.Credentials
import dev.phoneagent.core.site.SiteException
import dev.phoneagent.core.site.Session
import dev.phoneagent.core.site.Transport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val BASE = "https://realm.test"
private const val DOMAIN = "realm.test"

/** Scripted site: [answer] replies to each request; everything sent is kept for assertions. */
private class FakeTransport(private val answer: (HttpRequest) -> HttpResponse) : Transport {
    val sent = mutableListOf<HttpRequest>()
    override fun send(request: HttpRequest): HttpResponse {
        sent += request
        return answer(request)
    }
}

private fun loginOk(accessToken: String = "token-1", refreshToken: String = "refresh-1", userId: String = "u-1", expiresAt: Long = 1_700_000_000) =
    HttpResponse(200, """{"access_token":"$accessToken","refresh_token":"$refreshToken","expires_at":$expiresAt,"user":{"id":"$userId"}}""")

private fun session(accessToken: String = "token-1") = Session("$accessToken", "refresh-1", "u-1", 1_700_000_000_000)

class LoginTest {
    @Test
    fun `a 200 login parses all four session fields`() {
        val transport = FakeTransport { loginOk() }
        val client = Client(BASE, DOMAIN, transport)
        val result = client.login(Credentials("Tester-1", "pw"))
        val session = result.getOrThrow()
        assertEquals(Session("token-1", "refresh-1", "u-1", 1_700_000_000_000), session)
        // The e-mail is derived from the account, lowercased, non-alphanumerics stripped.
        assertTrue(transport.sent.single().body!!.contains("\"email\":\"acc-tester1@$DOMAIN\""), transport.sent.single().body!!)
    }

    @Test
    fun `login and refresh send the site's anon key`() {
        val transport = FakeTransport { loginOk() }
        val client = Client(BASE, DOMAIN, transport, anonKey = "anon-1")
        client.login(Credentials("tester1", "pw"))
        client.refresh(session())
        // GoTrue answers 401 without the apikey header; both calls must carry it.
        assertTrue(transport.sent.all { it.headers["apikey"] == "anon-1" }, transport.sent.map { it.headers }.toString())
    }

    @Test
    fun `a 401 login fails with the site's own msg`() {
        val transport = FakeTransport { HttpResponse(401, """{"msg":"账号或密码不对"}""") }
        val result = Client(BASE, DOMAIN, transport).login(Credentials("tester1", "wrong"))
        assertTrue(result.isFailure)
        assertTrue("账号或密码不对" in result.exceptionOrNull()!!.message!!, result.exceptionOrNull()!!.message!!)
        assertEquals(401, (result.exceptionOrNull() as SiteException).status)
    }

    @Test
    fun `a non-JSON body fails without throwing`() {
        val transport = FakeTransport { HttpResponse(200, "<html>维护中</html>") }
        val result = Client(BASE, DOMAIN, transport).login(Credentials("tester1", "pw"))
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is SiteException)
    }

    @Test
    fun `no tasks is an empty list`() {
        val transport = FakeTransport { HttpResponse(200, "[]") }
        val tasks = Client(BASE, DOMAIN, transport).tasks(session()).getOrThrow()
        assertEquals(emptyList(), tasks)
    }

    private fun task(id: String, linkUrl: String? = "https://realm.test/t/$id") =
        """{"id":"$id","name":"任务$id","platform":"小红书","points":3,"status":"active","link_type":"post",""" +
            """"link_url":${linkUrl?.let { "\"$it\"" } ?: "null"},"deadline":null}"""

    @Test
    fun `two tasks keep the site's order, and a null link_url is fine`() {
        val transport = FakeTransport { HttpResponse(200, "[${task("t1")},${task("t2", linkUrl = null)}]") }
        val tasks = Client(BASE, DOMAIN, transport).tasks(session()).getOrThrow()
        assertEquals(listOf("t1", "t2"), tasks.map { it.id })
        assertEquals("https://realm.test/t/t1", tasks[0].linkUrl)
        assertNull(tasks[1].linkUrl)
        assertEquals("", tasks[0].description)
        assertEquals("Bearer token-1", transport.sent.single().headers["Authorization"])
        assertTrue("description" in transport.sent.single().url, transport.sent.single().url)
    }

    @Test
    fun `tasks parses site description when present`() {
        val body = """[{"id":"t1","name":"30评论限1号1评","description":"评论，一个号只评论一次","platform":"抖音","points":5,"status":"active","link_type":"video","link_url":"https://v.douyin.com/x/","deadline":null}]"""
        val transport = FakeTransport { HttpResponse(200, body) }
        val tasks = Client(BASE, DOMAIN, transport).tasks(session()).getOrThrow()
        assertEquals("评论，一个号只评论一次", tasks.single().description)
    }

    @Test
    fun `refresh exchanges the refresh token for a new session`() {
        val transport = FakeTransport { request ->
            assertTrue("refresh_token" in request.body!!)
            loginOk(accessToken = "token-2")
        }
        val result = Client(BASE, DOMAIN, transport).refresh(session())
        assertEquals("token-2", result.getOrThrow().accessToken)
    }

    @Test
    fun `a failed refresh is a failure, not an exception`() {
        val transport = FakeTransport { HttpResponse(401, """{"msg":"刷新令牌已失效"}""") }
        val result = Client(BASE, DOMAIN, transport).refresh(session())
        assertTrue(result.isFailure)
        assertTrue("刷新令牌已失效" in result.exceptionOrNull()!!.message!!)
    }

    @Test
    fun `nickname login posts to the edge function and parses the session`() {
        val payload = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString("""{"sub":"u-9","exp":1700000000}""".toByteArray())
        val jwt = "h.$payload.s"
        val transport = FakeTransport { HttpResponse(200, """{"ok":true,"session":{"access_token":"$jwt","refresh_token":"r-9"}}""") }
        val client = Client(BASE, DOMAIN, transport, anonKey = "anon-1")
        val s = client.nicknameLogin("昵称A", "pw").getOrThrow()
        assertEquals("u-9", s.userId)
        assertEquals(1_700_000_000_000, s.expiresAtMs)
        assertEquals("r-9", s.refreshToken)
        val req = transport.sent.single()
        assertEquals("POST", req.method)
        assertTrue(req.url.endsWith("/functions/v1/nickname-login"), req.url)
        assertTrue(req.body!!.contains("\"action\":\"login\"") && req.body!!.contains("\"nickname\":\"昵称A\""), req.body!!)
        assertEquals("anon-1", req.headers["apikey"])
    }

    @Test
    fun `nickname login failure reports site error`() {
        val transport = FakeTransport { HttpResponse(200, """{"ok":false,"error":"昵称或密码不对"}""") }
        val r = Client(BASE, DOMAIN, transport, anonKey = "anon-1").nicknameLogin("x", "y")
        assertTrue(r.isFailure)
        assertTrue("昵称或密码不对" in r.exceptionOrNull()!!.message!!)
    }
}
