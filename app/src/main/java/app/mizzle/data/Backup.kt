package app.mizzle.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import org.json.JSONArray
import org.json.JSONObject

/**
 * Export / import of every setting (API key, appearance, alerts, custom alerts, places, the Easter egg)
 * as a JSON file. Leaves out alert history and the widget's cached text.
 */
object Backup {
    private val skipPrefixes = listOf("fired_", "seen_warnings", "w_", "wcfg_")

    /** Keys the app reads with a fixed type; a backup holding another type would crash every screen. */
    private val expected = mapOf(
        "tomorrow_key" to "s", "unlocked" to "b", "alerts" to "b", "lat" to "d", "lon" to "d",
        "place" to "s", "area" to "s", "rules_v1" to "s", "custom_rules_v1" to "s",
        "recent_places_v1" to "s", "saved_places_v1" to "s",
        "ap_theme" to "s", "ap_accent" to "s", "ap_size" to "s", "ap_font" to "s", "ap_sections" to "s",
        "ap_subtitle" to "b", "ap_compact" to "b", "ap_rain_min" to "i", "ap_hours" to "i",
        "live_rain" to "b", "words_loved_v1" to "ss", "words_banned_v1" to "ss",
    )

    private fun skip(name: String) = skipPrefixes.any { name.startsWith(it) }

    suspend fun export(ctx: Context): String {
        val data = JSONObject()
        ctx.prefs().asMap().forEach { (key, value) ->
            if (skip(key.name)) return@forEach
            val e = JSONObject()
            when (value) {
                is String -> e.put("t", "s").put("v", value)
                is Boolean -> e.put("t", "b").put("v", value)
                is Int -> e.put("t", "i").put("v", value)
                is Long -> e.put("t", "l").put("v", value)
                is Double -> e.put("t", "d").put("v", value)
                is Float -> e.put("t", "f").put("v", value.toDouble())
                is Set<*> -> e.put("t", "ss").put("v", JSONArray(value.map { it.toString() }))
                else -> return@forEach
            }
            data.put(key.name, e)
        }
        return JSONObject()
            .put("app", "mizzle")
            .put("version", 1)
            .put("note", "Contains your API key. Keep this file private.")
            .put("settings", data)
            .toString(2)
    }

    /** Returns how many settings were restored. Throws if the file isn't a Mizzle backup. */
    suspend fun import(ctx: Context, text: String): Int {
        val root = JSONObject(text)
        require(root.optString("app") == "mizzle") { "That isn't a Mizzle backup file." }
        val data = root.getJSONObject("settings")
        var count = 0
        ctx.dataStore.edit { m ->
            data.keys().forEach { name ->
                if (skip(name)) return@forEach
                val e = data.optJSONObject(name) ?: return@forEach
                val type = e.optString("t")
                if (expected[name]?.let { it != type } == true) return@forEach
                when (type) {
                    "s" -> m[stringPreferencesKey(name)] = e.getString("v")
                    "b" -> m[booleanPreferencesKey(name)] = e.getBoolean("v")
                    "i" -> m[intPreferencesKey(name)] = e.getInt("v")
                    "l" -> m[longPreferencesKey(name)] = e.getLong("v")
                    "d" -> m[doublePreferencesKey(name)] = e.getDouble("v")
                    "f" -> m[floatPreferencesKey(name)] = e.getDouble("v").toFloat()
                    "ss" -> {
                        val a = e.getJSONArray("v")
                        m[stringSetPreferencesKey(name)] = (0 until a.length()).map { a.getString(it) }.toSet()
                    }
                    else -> return@forEach
                }
                count++
            }
        }
        return count
    }
}
