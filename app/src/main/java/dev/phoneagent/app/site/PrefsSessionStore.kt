package dev.phoneagent.app.site

import android.content.Context
import dev.phoneagent.core.site.Session
import dev.phoneagent.core.site.SessionStore
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** [Session]'s persistence across app restarts: one JSON string in SharedPreferences. */
class PrefsSessionStore(context: Context) : SessionStore {
    private val prefs = context.getSharedPreferences("site_session", Context.MODE_PRIVATE)

    override fun load(): Session? {
        val raw = prefs.getString(KEY, null) ?: return null
        return runCatching {
            val obj = Json.parseToJsonElement(raw).jsonObject
            Session(
                accessToken = obj.getValue("accessToken").jsonPrimitive.content,
                refreshToken = obj.getValue("refreshToken").jsonPrimitive.content,
                userId = obj.getValue("userId").jsonPrimitive.content,
                expiresAtMs = obj.getValue("expiresAtMs").jsonPrimitive.content.toLong(),
            )
        }.getOrNull()
    }

    override fun save(session: Session) {
        val json = JsonObject(
            mapOf(
                "accessToken" to JsonPrimitive(session.accessToken),
                "refreshToken" to JsonPrimitive(session.refreshToken),
                "userId" to JsonPrimitive(session.userId),
                "expiresAtMs" to JsonPrimitive(session.expiresAtMs),
            ),
        ).toString()
        prefs.edit().putString(KEY, json).apply()
    }

    private companion object {
        const val KEY = "session"
    }
}
