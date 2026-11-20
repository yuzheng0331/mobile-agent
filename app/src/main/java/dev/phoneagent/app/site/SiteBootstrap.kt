package dev.phoneagent.app.site

import dev.phoneagent.core.run.HttpRequest
import dev.phoneagent.core.site.Transport
import java.net.URI
import java.util.Base64

/** The three values [dev.phoneagent.core.site.Client] needs, discovered instead of typed in (I1/U1: no manual server address). */
data class SiteEndpoints(val base: String, val domain: String, val anonKey: String)

/**
 * Fetches the site's homepage and its main JS bundle, and parses [SiteEndpoints] out of them. This
 * depends on two pieces of the site frontend's structure staying as they are:
 *  (a) the homepage has exactly one `<script type="module" src="…">` entry tag (Vite's default
 *      `index.html` output);
 *  (b) that bundle carries, as plain text, the Supabase URL (or a `VITE_SUPABASE_URL` key next to
 *      it), an anon-role JWT, and the `acc-${...}@domain` login-email template literal.
 * If either changes shape, [discover] fails at that step and says which one.
 */
class SiteBootstrap(private val transport: Transport) {

    fun discover(siteUrl: String): Result<SiteEndpoints> {
        val home = transport.send(HttpRequest("GET", siteUrl, emptyMap(), null))
        if (home.status !in 200..299) return Result.failure(Exception("首页：站点返回状态 ${home.status}"))

        // Structure (a): the homepage loads the app through one module script tag.
        val scriptSrc = SCRIPT_SRC.find(home.body)?.groupValues?.get(1)
            ?: return Result.failure(Exception("首页：没找到 <script type=\"module\" src=\"…\">"))
        val bundle = transport.send(HttpRequest("GET", resolve(siteUrl, scriptSrc), emptyMap(), null))
        if (bundle.status !in 200..299) return Result.failure(Exception("bundle：站点返回状态 ${bundle.status}"))

        // Structure (b): three literals inlined in the bundle by Vite's build.
        val base = SUPABASE_URL.find(bundle.body)?.groupValues?.get(1)
            ?: FALLBACK_BASE.find(bundle.body)?.value
            ?: return Result.failure(Exception("地址：bundle 里既没有 VITE_SUPABASE_URL 也没有 backend.miaoda.online 的地址"))
        val anonKey = anonJwt(bundle.body)
            ?: return Result.failure(Exception("密钥：bundle 里找不到 role=anon 的 JWT"))
        val domain = ACCOUNT_DOMAIN.find(bundle.body)?.groupValues?.get(1)
            ?: return Result.failure(Exception("域名：bundle 里找不到 acc-\${...}@域名 模板"))

        return Result.success(SiteEndpoints(base, domain, anonKey))
    }

    private fun resolve(siteUrl: String, src: String) = if (src.startsWith("http")) src else URI(siteUrl).resolve(src).toString()

    /** The first JWT-shaped token in [text] whose base64 payload decodes to a `"role":"anon"` claim. */
    private fun anonJwt(text: String): String? = JWT.findAll(text).map { it.value }.firstOrNull { token ->
        val payload = token.split(".").getOrNull(1) ?: return@firstOrNull false
        val padded = payload + "=".repeat((4 - payload.length % 4) % 4)
        val decoded = runCatching { String(Base64.getUrlDecoder().decode(padded)) }.getOrNull()
        decoded != null && ROLE_ANON.containsMatchIn(decoded)
    }

    private companion object {
        val SCRIPT_SRC = Regex("""<script[^>]*type="module"[^>]*src="([^"]+)"""")
        val SUPABASE_URL = Regex("""VITE_SUPABASE_URL["':\s]*["'`]([^"'`]+)["'`]""")
        val FALLBACK_BASE = Regex("""https://backend\.miaoda\.online/projects/supabase\d+""")
        val JWT = Regex("""eyJ[A-Za-z0-9_-]+\.eyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+""")
        val ROLE_ANON = Regex(""""role"\s*:\s*"anon"""")
        // The site's fixed login-email template (see core.site.Client.login): acc-${...}@<domain>.
        val ACCOUNT_DOMAIN = Regex("""acc-\$\{[^}]+\}[^@]*@([\w.-]+\.[a-z]{2,})""")
    }
}
