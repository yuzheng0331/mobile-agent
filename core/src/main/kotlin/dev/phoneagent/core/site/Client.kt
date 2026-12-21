package dev.phoneagent.core.site

import dev.phoneagent.core.run.HttpRequest
import dev.phoneagent.core.run.HttpResponse
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayOutputStream
import java.util.UUID

/** What a run sends an [HttpRequest] through: the app wires the real network, tests script it. */
fun interface Transport {
    fun send(request: HttpRequest): HttpResponse
}

data class Credentials(val account: String, val password: String)

data class Session(val accessToken: String, val refreshToken: String, val userId: String, val expiresAtMs: Long)

data class Submission(val taskId: String, val imagePath: String)

data class Task(
    val id: String,
    val name: String,
    val platform: String,
    val points: Int,
    val status: String,
    val linkType: String,
    val linkUrl: String?,
    val deadline: String?,
    val description: String = "",
)

/** A site call that failed: [status] is the HTTP status (0 if no answer), [message] the site's own wording. */
class SiteException(message: String, val status: Int) : Exception(message)

private val JSON_HEADERS = mapOf("Content-Type" to "application/json", "Accept" to "application/json")

/**
 * The app's own account backend: GoTrue password login, token refresh, and the task list. Not a
 * pack's `site` (that is per-pack, declared in the task package) — this is the one account the
 * app itself logs into. Every byte goes through [transport]; this class never talks to the
 * network directly (invariant 1: networking code stays in one place).
 */
class Client(
    private val base: String,
    private val domain: String,
    private val transport: Transport,
    private val anonKey: String = "",
) {

    /** GoTrue rejects requests without the site's anon key; add it when we know it. */
    private fun authHeaders() = if (anonKey.isEmpty()) JSON_HEADERS else JSON_HEADERS + ("apikey" to anonKey)

    /** Maps [credentials] to a fixed e-mail under [domain] and asks for a password-grant token. */
    fun login(credentials: Credentials): Result<Session> {
        val email = "acc-" + credentials.account.lowercase().filter { it.isLetterOrDigit() } + "@" + domain
        val body = JsonObject(mapOf("email" to JsonPrimitive(email), "password" to JsonPrimitive(credentials.password))).toString()
        return parseSession(transport.send(HttpRequest("POST", "$base/auth/v1/token?grant_type=password", authHeaders(), body)))
    }

    /**
     * 网站新增的「昵称登录」：走站点的 Edge Function nickname-login
     * （POST {action:"login", nickname, password} → {ok, session:{access_token, refresh_token}}）。
     */
    fun nicknameLogin(nickname: String, password: String): Result<Session> {
        val body = JsonObject(mapOf(
            "action" to JsonPrimitive("login"),
            "nickname" to JsonPrimitive(nickname),
            "password" to JsonPrimitive(password),
        )).toString()
        val headers = authHeaders() + if (anonKey.isEmpty()) emptyMap() else mapOf("Authorization" to "Bearer $anonKey")
        val response = transport.send(HttpRequest("POST", "$base/functions/v1/nickname-login", headers, body))
        val parsed = runCatching { Json.parseToJsonElement(response.body).jsonObject }.getOrNull()
            ?: return Result.failure(SiteException("返回的不是 JSON", response.status))
        val ok = parsed["ok"]?.jsonPrimitive?.content == "true"
        if (!ok) {
            val error = parsed["error"]?.jsonPrimitive?.contentOrNull
            return Result.failure(SiteException(error ?: "昵称登录失败（${response.status}）", response.status))
        }
        val session = parsed["session"]?.jsonObject
            ?: return Result.failure(SiteException("昵称登录没有返回 session", response.status))
        val access = session["access_token"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val refresh = session["refresh_token"]?.jsonPrimitive?.contentOrNull.orEmpty()
        if (access.isBlank() || refresh.isBlank()) {
            return Result.failure(SiteException("昵称登录返回的 session 不完整", response.status))
        }
        val claims = jwtClaims(access)
        val userId = session["user"]?.jsonObject?.get("id")?.jsonPrimitive?.contentOrNull
            ?: claims?.get("sub")?.jsonPrimitive?.contentOrNull
        val expSec = session["expires_at"]?.jsonPrimitive?.contentOrNull?.toLongOrNull()
            ?: claims?.get("exp")?.jsonPrimitive?.contentOrNull?.toLongOrNull()
        if (userId.isNullOrBlank() || expSec == null) {
            return Result.failure(SiteException("昵称登录返回的 session 缺字段", response.status))
        }
        return Result.success(Session(access, refresh, userId, expSec * 1000))
    }

    /** JWT 的 payload（不验签，只读 sub/exp）。 */
    private fun jwtClaims(token: String): JsonObject? {
        val parts = token.split('.')
        if (parts.size < 2) return null
        return runCatching {
            val bytes = java.util.Base64.getUrlDecoder().decode(parts[1])
            Json.parseToJsonElement(String(bytes)).jsonObject
        }.getOrNull()
    }

    /** Exchanges [session]'s refresh token for a new one; call this once after a 401 and retry. */
    fun refresh(session: Session): Result<Session> {
        val body = JsonObject(mapOf("refresh_token" to JsonPrimitive(session.refreshToken))).toString()
        return parseSession(transport.send(HttpRequest("POST", "$base/auth/v1/token?grant_type=refresh_token", authHeaders(), body)))
    }

    /** The account's task list, in the order the site returns it. */
    fun tasks(session: Session): Result<List<Task>> {
        val headers = mapOf(
            "Accept" to "application/json",
            "Authorization" to "Bearer ${session.accessToken}",
        ) + if (anonKey.isEmpty()) emptyMap() else mapOf("apikey" to anonKey)
        val url = "$base/rest/v1/tasks?select=id,name,description,platform,points,status,link_type,link_url,deadline&order=created_at.desc"
        val response = transport.send(HttpRequest("GET", url, headers, null))
        if (response.status !in 200..299) return Result.failure(siteError(response))
        return try {
            val rows = Json.parseToJsonElement(response.body) as JsonArray
            Result.success(rows.map { row ->
                val obj = row as JsonObject
                Task(
                    id = obj.getValue("id").jsonPrimitive.content,
                    name = obj.getValue("name").jsonPrimitive.content,
                    platform = obj.getValue("platform").jsonPrimitive.content,
                    points = obj.getValue("points").jsonPrimitive.content.toInt(),
                    status = obj.getValue("status").jsonPrimitive.content,
                    linkType = obj.getValue("link_type").jsonPrimitive.content,
                    linkUrl = (obj["link_url"] as? JsonPrimitive)?.contentOrNull,
                    deadline = (obj["deadline"] as? JsonPrimitive)?.contentOrNull,
                    description = (obj["description"] as? JsonPrimitive)?.contentOrNull ?: "",
                )
            })
        } catch (e: Exception) {
            Result.failure(SiteException("返回的结构不对", response.status))
        }
    }

    fun submissions(session: Session): Result<List<Submission>> = runCatching {
        val headers = authHeaders() + ("Authorization" to "Bearer ${session.accessToken}")
        val response = transport.send(HttpRequest("GET", "$base/rest/v1/submissions?user_id=eq.${session.userId}&select=task_id,image_path", headers, null))
        if (response.status !in 200..299) throw siteError(response)
        (Json.parseToJsonElement(response.body) as JsonArray).map { row ->
            val obj = row.jsonObject
            Submission(obj.getValue("task_id").jsonPrimitive.content, obj.getValue("image_path").jsonPrimitive.content)
        }
    }

    /** Writes one `submissions` row; success returns the new row's id. A duplicate is the site's own refusal, not a special case here. */
    fun submit(session: Session, taskId: String, imagePath: String, source: String = "manual"): Result<String> {
        val headers = mapOf(
            "Authorization" to "Bearer ${session.accessToken}",
            "apikey" to anonKey,
            "Content-Type" to "application/json",
            "Prefer" to "return=representation",
        )
        val body = JsonObject(mapOf(
            "task_id" to JsonPrimitive(taskId),
            "user_id" to JsonPrimitive(session.userId),
            "image_path" to JsonPrimitive(imagePath),
            "source" to JsonPrimitive(source),
        )).toString()
        val response = transport.send(HttpRequest("POST", "$base/rest/v1/submissions", headers, body))
        if (response.status !in 200..299) return Result.failure(uploadError(response))
        return try {
            val id = (Json.parseToJsonElement(response.body) as JsonArray).firstOrNull()?.jsonObject?.get("id")?.jsonPrimitive?.contentOrNull
            id?.let { Result.success(it) } ?: Result.failure(SiteException("站点没有返回记录", response.status))
        } catch (e: Exception) {
            Result.failure(SiteException("返回的结构不对", response.status))
        }
    }

    /** Multipart-uploads [bytes] under [dir]; [field] names the form part holding the bytes. Returns the site's `url`. */
    fun upload(session: Session, bytes: ByteArray, dir: String, field: String = "file", function: String = "tos-upload"): Result<String> {
        val boundary = UUID.randomUUID().toString()
        val headers = mapOf(
            "Authorization" to "Bearer ${session.accessToken}",
            "apikey" to anonKey,
            "Content-Type" to "multipart/form-data; boundary=$boundary",
        )
        val request = HttpRequest("POST", "$base/functions/v1/$function", headers, null, multipartBody(boundary, bytes, dir, field))
        val response = transport.send(request)
        if (response.status !in 200..299) return Result.failure(uploadError(response))
        val url = runCatching { Json.parseToJsonElement(response.body).jsonObject["url"]?.jsonPrimitive?.contentOrNull }.getOrNull()
        return url?.let { Result.success(it) } ?: Result.failure(uploadError(response))
    }

    private fun multipartBody(boundary: String, bytes: ByteArray, dir: String, field: String): ByteArray {
        val out = ByteArrayOutputStream()
        fun write(text: String) = out.write(text.toByteArray(Charsets.UTF_8))
        write("--$boundary\r\n")
        write("Content-Disposition: form-data; name=\"$field\"; filename=\"upload.jpg\"\r\n")
        write("Content-Type: image/jpeg\r\n\r\n")
        out.write(bytes)
        write("\r\n--$boundary\r\n")
        write("Content-Disposition: form-data; name=\"dir\"\r\n\r\n")
        write(dir)
        write("\r\n--$boundary--\r\n")
        return out.toByteArray()
    }

    /** The site's own text (truncated): any non-2xx answer, or (for [upload]) a 2xx one missing `url`. */
    private fun uploadError(response: HttpResponse) = SiteException(response.body.take(300), response.status)

    private fun parseSession(response: HttpResponse): Result<Session> {
        if (response.status !in 200..299) return Result.failure(siteError(response))
        return try {
            val obj = Json.parseToJsonElement(response.body).jsonObject
            Result.success(Session(
                accessToken = obj.getValue("access_token").jsonPrimitive.content,
                refreshToken = obj.getValue("refresh_token").jsonPrimitive.content,
                userId = obj.getValue("user").jsonObject.getValue("id").jsonPrimitive.content,
                expiresAtMs = obj.getValue("expires_at").jsonPrimitive.content.toLong() * 1000,
            ))
        } catch (e: Exception) {
            Result.failure(SiteException("返回的不是 JSON", response.status))
        }
    }

    /** The site's own [msg], when it sent one as JSON; otherwise a generic message with the status. */
    private fun siteError(response: HttpResponse): SiteException {
        val msg = runCatching { Json.parseToJsonElement(response.body).jsonObject["msg"]?.jsonPrimitive?.contentOrNull }.getOrNull()
        return SiteException(msg ?: if (response.status == 401) "会话已过期，请重新登录（401）" else "站点返回状态 ${response.status}", response.status)
    }
}
