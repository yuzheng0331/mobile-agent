package dev.phoneagent.core.site

import dev.phoneagent.core.run.Http
import dev.phoneagent.core.run.HttpRequest
import dev.phoneagent.core.run.HttpResponse

/** 会话的持久化：Android 侧用 SharedPreferences，测试用内存。 */
interface SessionStore {
    fun load(): Session?
    fun save(session: Session)
}

/**
 * 把 [Client] 的会话接到 pack 的 Http 上：请求自动带 Bearer，
 * 401 时刷新一次并重试；刷新后写回 [store]。
 */
class SiteHttp(
    private val client: Client,
    private var session: Session,
    private val store: SessionStore,
    private val transport: Transport,
) : Http {
    override val userId: String
        get() = session.userId

    /** The session in hand, after any refresh: other callers must not hold a stale copy. */
    fun current(): Session = session

    /** Accept a same-user session returned by the embedded site. */
    fun adopt(updated: Session) {
        if (updated.userId != session.userId) return
        session = updated
        store.save(updated)
    }

    /** Refreshes on demand (before a call that would otherwise 401). False when the refresh fails. */
    fun refreshNow(): Boolean {
        val refreshed = client.refresh(session).getOrNull() ?: return false
        session = refreshed
        store.save(refreshed)
        return true
    }

    override fun send(request: HttpRequest): HttpResponse {
        val response = transport.send(withAuth(request))
        if (response.status != 401) return response
        val refreshed = client.refresh(session).getOrNull() ?: return response
        session = refreshed
        store.save(refreshed)
        return transport.send(withAuth(request))
    }

    private fun withAuth(request: HttpRequest) =
        request.copy(headers = request.headers + ("Authorization" to "Bearer ${session.accessToken}"))
}
