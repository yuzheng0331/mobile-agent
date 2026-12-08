package dev.phoneagent.app.site

import android.content.Context
import dev.phoneagent.core.progress.ProgressStore
import dev.phoneagent.core.progress.normalizeLegacyProgressKeys
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** [ProgressStore] 的手机实现：一段 JSON 存在 SharedPreferences 里。 */
class PrefsProgressStore(context: Context) : ProgressStore {
    private val prefs = context.getSharedPreferences("progress", Context.MODE_PRIVATE)

    override fun load(): Map<String, String> {
        val raw = prefs.getString(KEY, null) ?: return emptyMap()
        val parsed = runCatching {
            Json.parseToJsonElement(raw).jsonObject.mapValues { it.value.jsonPrimitive.content }
        }.getOrDefault(emptyMap())
        return normalizeLegacyProgressKeys(parsed)
    }

    override fun save(all: Map<String, String>) {
        val json = JsonObject(all.mapValues { JsonPrimitive(it.value) }).toString()
        prefs.edit().putString(KEY, json).apply()
    }

    private companion object {
        const val KEY = "progress"
    }
}
