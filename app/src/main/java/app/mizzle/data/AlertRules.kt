package app.mizzle.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class ThresholdSpec(
    val label: String,
    val unit: String,
    val default: Double,
    val min: Double,
    val max: Double,
    val step: Double,
)

/** Built-in alerts. [defaultTime] is minutes after midnight, or null for "whenever it happens". */
enum class RuleKind(
    val title: String,
    val description: String,
    val defaultOn: Boolean,
    val defaultTime: Int?,
    val threshold: ThresholdSpec?,
) {
    DAILY("Daily forecast", "A morning summary of the day ahead.", true, 7 * 60 + 30, null),
    SEVERE("Met Office warnings", "Yellow, amber and red warnings that mention your area.", true, null, null),
    PRECIP(
        "Rain starting soon", "Heads-up before rain or snow starts. Minute-accurate with a Tomorrow.io key.", true, null,
        ThresholdSpec("Warn me up to", "min before", 30.0, 10.0, 60.0, 5.0),
    ),
    RAIN_STOP(
        "Rain stopping", "Heads-up when the rain is about to stop.", false, null,
        ThresholdSpec("Tell me up to", "min before", 15.0, 5.0, 30.0, 5.0),
    ),
    THUNDER("Thunderstorms", "Storms forecast near you in the next 3 hours.", true, null, null),
    UMBRELLA(
        "Take an umbrella", "Morning nudge when rain is likely during the day.", true, 7 * 60 + 30,
        ThresholdSpec("Chance of rain at least", "%", 60.0, 30.0, 90.0, 10.0),
    ),
    FROST(
        "Frost tonight", "Evening warning when it'll drop below freezing overnight.", true, 19 * 60,
        ThresholdSpec("Overnight low at or below", "°C", 0.0, -5.0, 3.0, 1.0),
    ),
    FREEZING_DAY(
        "Freezing day", "Morning warning when it stays below freezing all day.", true, 7 * 60 + 30,
        ThresholdSpec("Daytime high at or below", "°C", 0.0, -5.0, 3.0, 1.0),
    ),
    WIND(
        "High winds", "Strong gusts forecast in the next 6 hours.", true, null,
        ThresholdSpec("Gusts at least", "mph", 45.0, 25.0, 70.0, 5.0),
    ),
    HOT_DAY(
        "Hot day", "Morning heads-up for a hot one.", true, 8 * 60,
        ThresholdSpec("High at least", "°C", 27.0, 20.0, 35.0, 1.0),
    ),
    HEATWAVE(
        "Heatwave", "Three or more hot days in a row coming up.", true, 8 * 60,
        ThresholdSpec("Every day at least", "°C", 25.0, 20.0, 32.0, 1.0),
    ),
    SUNSCREEN(
        "Sunscreen reminder", "When the UV index gets high.", true, 9 * 60,
        ThresholdSpec("UV index at least", "", 6.0, 3.0, 10.0, 1.0),
    ),
    AIR(
        "Poor air quality", "European air quality index (20 fair, 40 moderate, 60 poor, 80 very poor).", false, 8 * 60,
        ThresholdSpec("AQI at least", "", 60.0, 20.0, 100.0, 10.0),
    ),
    POLLEN(
        "Pollen", "Hay fever heads-up. Level 1 is moderate, 2 high, 3 very high.", false, 8 * 60,
        ThresholdSpec("Level at least", "", 2.0, 1.0, 3.0, 1.0),
    ),
    SNOW_DAY(
        "Snow day", "Evening warning when snow will settle tomorrow.", true, 20 * 60,
        ThresholdSpec("Snow at least", "cm", 1.0, 0.5, 10.0, 0.5),
    ),
}

const val ALL_DAYS = 127

/** Days of the week as a bitmask: bit 0 = Monday ... bit 6 = Sunday. */
fun dayOn(mask: Int, isoDay: Int) = mask and (1 shl (isoDay - 1)) != 0

private val DAY_NAMES = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
fun dayName(i: Int) = DAY_NAMES[i]

/** Null when it runs every day. */
fun daysLabel(mask: Int): String? = when (mask and ALL_DAYS) {
    ALL_DAYS -> null
    31 -> "Weekdays"
    96 -> "Weekends"
    0 -> "Never"
    else -> DAY_NAMES.filterIndexed { i, _ -> mask and (1 shl i) != 0 }.joinToString(", ")
}

data class RuleSetting(val enabled: Boolean, val time: Int?, val threshold: Double?, val days: Int = ALL_DAYS)

enum class Metric(val label: String, val unit: String) {
    TEMP("Temperature", "°C"),
    FEELS("Feels like", "°C"),
    RAIN_CHANCE("Chance of rain", "%"),
    RAIN_MM("Rain", "mm/h"),
    GUST("Wind gusts", "mph"),
    WIND("Wind speed", "mph"),
    UV("UV index", ""),
    HUMIDITY("Humidity", "%"),
    SNOW("Snowfall", "cm/h"),
    AQI("Air quality index", ""),
    ;

    fun of(h: Hour, air: AirQuality?): Double? = when (this) {
        TEMP -> h.tempC
        FEELS -> h.feelsLikeC
        RAIN_CHANCE -> h.precipProbability?.toDouble()
        RAIN_MM -> h.precipMm
        GUST -> h.gustMph
        WIND -> h.windMph
        UV -> h.uv
        HUMIDITY -> h.humidity.toDouble()
        SNOW -> h.snowCm
        AQI -> air?.hourly?.firstOrNull { (t, _) -> t >= h.timeMillis - 30 * 60_000L }?.second?.toDouble()
    }
}

enum class Scope(val label: String) {
    NEXT_12H("Any time in the next 12 hours"),
    TODAY("Today (daytime)"),
    TOMORROW("Tomorrow (daytime)"),
}

data class CustomRule(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val metric: Metric,
    val above: Boolean,
    val value: Double,
    val scope: Scope,
    /** Minutes after midnight to check, for TODAY / TOMORROW. */
    val time: Int = 7 * 60 + 30,
    val enabled: Boolean = true,
    val days: Int = ALL_DAYS,
)

data class AlertConfig(
    val settings: Map<RuleKind, RuleSetting>,
    val custom: List<CustomRule>,
) {
    fun of(k: RuleKind): RuleSetting = settings[k] ?: RuleSetting(k.defaultOn, k.defaultTime, k.threshold?.default)
}

private val RULES = stringPreferencesKey("rules_v1")
private val CUSTOM = stringPreferencesKey("custom_rules_v1")

private fun Preferences.toAlertConfig(): AlertConfig {
    val settings = HashMap<RuleKind, RuleSetting>()
    runCatching {
        val o = JSONObject(this[RULES] ?: "{}")
        for (k in RuleKind.values()) {
            val r = o.optJSONObject(k.name) ?: continue
            settings[k] = RuleSetting(
                enabled = r.optBoolean("e", k.defaultOn),
                time = if (r.has("t")) r.getInt("t") else k.defaultTime,
                threshold = if (r.has("v")) r.getDouble("v") else k.threshold?.default,
                days = r.optInt("d", ALL_DAYS),
            )
        }
    }
    val custom = runCatching {
        val a = JSONArray(this[CUSTOM] ?: "[]")
        (0 until a.length()).mapNotNull { i ->
            val o = a.getJSONObject(i)
            runCatching {
                CustomRule(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    metric = Metric.valueOf(o.getString("metric")),
                    above = o.getBoolean("above"),
                    value = o.getDouble("value"),
                    scope = Scope.valueOf(o.getString("scope")),
                    time = o.optInt("time", 7 * 60 + 30),
                    enabled = o.optBoolean("enabled", true),
                    days = o.optInt("days", ALL_DAYS),
                )
            }.getOrNull()
        }
    }.getOrDefault(emptyList())
    return AlertConfig(settings, custom)
}

fun Context.alertConfigFlow(): Flow<AlertConfig> = dataStore.data.map { it.toAlertConfig() }

suspend fun Context.alertConfig(): AlertConfig = dataStore.data.first().toAlertConfig()

suspend fun Context.saveRule(kind: RuleKind, setting: RuleSetting) {
    editPrefs { p ->
        val o = runCatching { JSONObject(p[RULES] ?: "{}") }.getOrDefault(JSONObject())
        o.put(kind.name, JSONObject().apply {
            put("e", setting.enabled)
            setting.time?.let { put("t", it) }
            setting.threshold?.let { put("v", it) }
            if (setting.days != ALL_DAYS) put("d", setting.days)
        })
        p[RULES] = o.toString()
    }
}

suspend fun Context.saveCustomRules(rules: List<CustomRule>) {
    val a = JSONArray()
    rules.forEach { r ->
        a.put(JSONObject().apply {
            put("id", r.id); put("name", r.name); put("metric", r.metric.name)
            put("above", r.above); put("value", r.value); put("scope", r.scope.name)
            put("time", r.time); put("enabled", r.enabled); put("days", r.days)
        })
    }
    editPrefs { it[CUSTOM] = a.toString() }
}

fun formatTime(minutes: Int): String = String.format(java.util.Locale.UK, "%02d:%02d", minutes / 60, minutes % 60)

fun formatNumber(v: Double): String = if (v == Math.floor(v)) v.toLong().toString() else String.format(java.util.Locale.UK, "%.1f", v)
