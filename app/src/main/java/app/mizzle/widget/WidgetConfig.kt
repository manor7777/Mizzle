package app.mizzle.widget

import android.content.Context
import androidx.datastore.preferences.core.stringPreferencesKey
import app.mizzle.data.Place
import app.mizzle.data.editPrefs
import app.mizzle.data.prefs
import org.json.JSONObject

enum class TapAction(val label: String) { OPEN_APP("Open the app"), REFRESH("Refresh only") }

enum class WidgetTheme(val label: String) {
    APP("Same as app"), LIGHT("Light"), DARK("Dark"), BLACK("Black"), CLEAR("Transparent"), NEBULA("Nebula")
}

enum class WidgetText(val label: String, val scale: Float) { SMALL("Small", 0.85f), MEDIUM("Medium", 1f), LARGE("Large", 1.2f) }

/** Per-widget settings, keyed by the Android app widget id. */
data class WidgetConfig(
    /** null = my location. */
    val place: Place? = null,
    val tap: TapAction = TapAction.OPEN_APP,
    val theme: WidgetTheme = WidgetTheme.APP,
    /** Background opacity, 0-100. */
    val opacity: Int = 100,
    val text: WidgetText = WidgetText.MEDIUM,
    val showHeadline: Boolean = true,
    val showSubtitle: Boolean = true,
    val showDate: Boolean = true,
    val showTempPlace: Boolean = true,
    val showRainSentence: Boolean = true,
    val showRainBars: Boolean = true,
    val showHourly: Boolean = true,
    val showDaily: Boolean = true,
    val showUpdated: Boolean = true,
    val rainMinutes: Int = 120,
) {
    val locationKey: String get() = place?.key ?: HOME

    fun toJson(): String = JSONObject().apply {
        place?.let { put("place", JSONObject().put("n", it.name).put("r", it.region).put("lat", it.lat).put("lon", it.lon)) }
        put("tap", tap.name); put("theme", theme.name); put("opacity", opacity); put("text", text.name)
        put("headline", showHeadline); put("subtitle", showSubtitle); put("date", showDate); put("tempPlace", showTempPlace)
        put("rainSentence", showRainSentence); put("rainBars", showRainBars); put("hourly", showHourly)
        put("daily", showDaily); put("updated", showUpdated); put("rainMinutes", rainMinutes)
    }.toString()

    companion object {
        const val HOME = "home"

        fun fromJson(s: String?): WidgetConfig {
            if (s.isNullOrBlank()) return WidgetConfig()
            return runCatching {
                val o = JSONObject(s)
                val d = WidgetConfig()
                WidgetConfig(
                    place = o.optJSONObject("place")?.let { Place(it.getString("n"), it.optString("r"), it.getDouble("lat"), it.getDouble("lon")) },
                    tap = runCatching { TapAction.valueOf(o.getString("tap")) }.getOrDefault(d.tap),
                    theme = runCatching { WidgetTheme.valueOf(o.getString("theme")) }.getOrDefault(d.theme),
                    opacity = o.optInt("opacity", d.opacity),
                    text = runCatching { WidgetText.valueOf(o.getString("text")) }.getOrDefault(d.text),
                    showHeadline = o.optBoolean("headline", true),
                    showSubtitle = o.optBoolean("subtitle", true),
                    showDate = o.optBoolean("date", true),
                    showTempPlace = o.optBoolean("tempPlace", true),
                    showRainSentence = o.optBoolean("rainSentence", true),
                    showRainBars = o.optBoolean("rainBars", true),
                    showHourly = o.optBoolean("hourly", true),
                    showDaily = o.optBoolean("daily", true),
                    showUpdated = o.optBoolean("updated", true),
                    rainMinutes = o.optInt("rainMinutes", d.rainMinutes),
                )
            }.getOrDefault(WidgetConfig())
        }
    }
}

private fun cfgKey(id: Int) = stringPreferencesKey("wcfg_$id")

suspend fun Context.widgetConfig(appWidgetId: Int): WidgetConfig = WidgetConfig.fromJson(prefs()[cfgKey(appWidgetId)])

/** Forget settings for widgets that were removed from the home screen. */
suspend fun Context.deleteWidgetConfigs(ids: IntArray) = editPrefs { p -> ids.forEach { p.remove(cfgKey(it)) } }

suspend fun Context.saveWidgetConfig(appWidgetId: Int, c: WidgetConfig) = editPrefs { it[cfgKey(appWidgetId)] = c.toJson() }
