package dev.phoneagent.app.site

import android.content.Context

/** The app's own account backend's address, filled in by the user at first use (I1/U1: never in the repo). */
data class SiteConfig(val base: String, val domain: String, val anonKey: String)

class SiteConfigStore(context: Context) {
    private val prefs = context.getSharedPreferences("site_config", Context.MODE_PRIVATE)

    fun load(): SiteConfig? {
        val base = prefs.getString(BASE, null) ?: return null
        val domain = prefs.getString(DOMAIN, null) ?: return null
        val anonKey = prefs.getString(ANON_KEY, null) ?: return null
        return SiteConfig(base, domain, anonKey)
    }

    fun save(config: SiteConfig) {
        prefs.edit()
            .putString(BASE, config.base)
            .putString(DOMAIN, config.domain)
            .putString(ANON_KEY, config.anonKey)
            .apply()
    }

    private companion object {
        const val BASE = "base"
        const val DOMAIN = "domain"
        const val ANON_KEY = "anonKey"
    }
}
