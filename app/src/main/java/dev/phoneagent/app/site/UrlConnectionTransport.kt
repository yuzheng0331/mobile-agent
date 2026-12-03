package dev.phoneagent.app.site

import dev.phoneagent.core.link.Resolver
import dev.phoneagent.core.run.HttpRequest
import dev.phoneagent.core.run.HttpResponse
import dev.phoneagent.core.run.MAX_RESPONSE_CHARS
import dev.phoneagent.core.site.Transport
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * [Transport] over [HttpURLConnection]: this is where the app's own-site bytes actually leave the
 * phone (invariant 1: networking code stays in one place). Never follows a redirect, and stops
 * reading a body past [MAX_RESPONSE_CHARS] so a broken site can't fill memory.
 */
class UrlConnectionTransport : Transport, Resolver {
    override fun resolve(url: String): String? =
        send(HttpRequest("GET", url, emptyMap(), null)).takeIf { it.status == 302 }?.location

    override fun send(request: HttpRequest): HttpResponse {
        val connection = URL(request.url).openConnection() as HttpURLConnection
        return try {
            connection.requestMethod = request.method
            connection.instanceFollowRedirects = false
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            request.headers.forEach { (key, value) -> connection.setRequestProperty(key, value) }
            val body = request.bodyBytes ?: request.body?.toByteArray(Charsets.UTF_8)
            if (body != null) {
                connection.doOutput = true
                connection.outputStream.use { it.write(body) }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            HttpResponse(status, stream?.use(::readLimited) ?: "", connection.getHeaderField("Location"))
        } catch (e: Exception) {
            HttpResponse(0, e.message ?: "连接失败")
        } finally {
            connection.disconnect()
        }
    }

    /** Reads at most [MAX_RESPONSE_CHARS] characters; the site's answer is truncated past that. */
    private fun readLimited(stream: InputStream): String {
        val reader = stream.bufferedReader(Charsets.UTF_8)
        val text = StringBuilder()
        val buffer = CharArray(8192)
        while (text.length <= MAX_RESPONSE_CHARS) {
            val read = reader.read(buffer)
            if (read < 0) break
            text.append(buffer, 0, read)
        }
        return text.take(MAX_RESPONSE_CHARS).toString()
    }

    private companion object {
        const val TIMEOUT_MS = 20_000
    }
}
