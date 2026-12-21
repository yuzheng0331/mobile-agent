package dev.phoneagent.core.site

import kotlinx.serialization.json.*

fun Session.webStorageJson(nowMs: Long = System.currentTimeMillis()): String = buildJsonObject {
    put("access_token", accessToken)
    put("refresh_token", refreshToken)
    put("token_type", "bearer")
    put("expires_in", ((expiresAtMs - nowMs) / 1000).coerceAtLeast(0))
    put("expires_at", expiresAtMs / 1000)
    put("user", buildJsonObject { put("id", userId) })
}.toString()

fun parseWebSession(raw: String): Session? = runCatching {
    val obj = Json.parseToJsonElement(raw).jsonObject
    Session(
        obj.getValue("access_token").jsonPrimitive.content,
        obj.getValue("refresh_token").jsonPrimitive.content,
        obj.getValue("user").jsonObject.getValue("id").jsonPrimitive.content,
        Math.multiplyExact(obj.getValue("expires_at").jsonPrimitive.content.toLong(), 1000),
    ).also { require(it.accessToken.isNotBlank() && it.refreshToken.isNotBlank() && it.userId.isNotBlank() && it.expiresAtMs > 0) }
}.getOrNull()
