package app.mizzle.widget

import android.content.Context
import androidx.datastore.preferences.core.stringPreferencesKey
import app.mizzle.data.Mood
import app.mizzle.data.Moods
import app.mizzle.data.Rain
import app.mizzle.data.RainState
import app.mizzle.data.WeatherBundle
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

/**
 * What a widget needs, cached per location so widgets render instantly and offline.
 * Rain timing is stored as clock times, so text never goes stale between refreshes.
 */
data class WidgetData(
    val place: String,
    val updatedMillis: Long,
    val utcOffsetSeconds: Int,
    val mood: Mood,
    val tempC: Double,
    val feelsC: Double,
    val gustMph: Double,
    val code: Int,
    val isDay: Boolean,
    val rainState: RainState?,
    /** When rain starts (STARTING) or stops (STOPPING). */
    val rainEventMillis: Long?,
    val rainHeavy: Boolean,
    val rainLight: Boolean,
    val rainSnow: Boolean,
    val rainHorizonMillis: Long?,
    /** (start, end, mm/h) */
    val points: List<Triple<Long, Long, Double>>,
    /** (time, temp, code, isDay, chance of rain) */
    val hours: List<HourCell>,
    val days: List<DayCell>,
) {
    data class HourCell(val t: Long, val temp: Double, val code: Int, val isDay: Boolean, val pp: Int?)
    data class DayCell(val t: Long, val code: Int, val max: Double, val min: Double, val pp: Int?)

    fun toJson(): String = JSONObject().apply {
        put("place", place); put("updated", updatedMillis); put("off", utcOffsetSeconds); put("mood", mood.name)
        put("temp", tempC); put("feels", feelsC); put("gust", gustMph); put("code", code); put("day", isDay)
        rainState?.let { put("rs", it.name) }; rainEventMillis?.let { put("re", it) }
        put("rh", rainHeavy); put("rl", rainLight); put("rsn", rainSnow); rainHorizonMillis?.let { put("rz", it) }
        put("pts", JSONArray().also { a -> points.forEach { a.put(JSONArray().put(it.first).put(it.second).put(it.third)) } })
        put("hrs", JSONArray().also { a -> hours.forEach { a.put(JSONArray().put(it.t).put(it.temp).put(it.code).put(it.isDay).put(it.pp ?: -1)) } })
        put("dys", JSONArray().also { a -> days.forEach { a.put(JSONArray().put(it.t).put(it.code).put(it.max).put(it.min).put(it.pp ?: -1)) } })
    }.toString()

    companion object {
        fun fromJson(s: String): WidgetData? = runCatching {
            val o = JSONObject(s)
            val pts = o.getJSONArray("pts")
            val hrs = o.getJSONArray("hrs")
            val dys = o.getJSONArray("dys")
            WidgetData(
                place = o.getString("place"),
                updatedMillis = o.getLong("updated"),
                utcOffsetSeconds = o.getInt("off"),
                mood = Mood.valueOf(o.getString("mood")),
                tempC = o.getDouble("temp"), feelsC = o.getDouble("feels"), gustMph = o.getDouble("gust"),
                code = o.getInt("code"), isDay = o.getBoolean("day"),
                rainState = if (o.has("rs")) RainState.valueOf(o.getString("rs")) else null,
                rainEventMillis = if (o.has("re")) o.getLong("re") else null,
                rainHeavy = o.getBoolean("rh"), rainLight = o.getBoolean("rl"), rainSnow = o.getBoolean("rsn"),
                rainHorizonMillis = if (o.has("rz")) o.getLong("rz") else null,
                points = (0 until pts.length()).map { val a = pts.getJSONArray(it); Triple(a.getLong(0), a.getLong(1), a.getDouble(2)) },
                hours = (0 until hrs.length()).map {
                    val a = hrs.getJSONArray(it)
                    HourCell(a.getLong(0), a.getDouble(1), a.getInt(2), a.getBoolean(3), a.getInt(4).takeIf { p -> p >= 0 })
                },
                days = (0 until dys.length()).map {
                    val a = dys.getJSONArray(it)
                    DayCell(a.getLong(0), a.getInt(1), a.getDouble(2), a.getDouble(3), a.getInt(4).takeIf { p -> p >= 0 })
                },
            )
        }.getOrNull()

        fun from(b: WeatherBundle, place: String): WidgetData {
            val now = System.currentTimeMillis()
            val c = b.forecast.current
            val rain = Rain.summarise(b.nowcast, now)
            val event = rain?.minutes?.let { now + it * 60_000L }
            return WidgetData(
                place = place,
                updatedMillis = b.fetchedAtMillis,
                utcOffsetSeconds = b.forecast.utcOffsetSeconds,
                mood = Moods.classify(c, rain),
                tempC = c.tempC, feelsC = c.feelsLikeC, gustMph = c.gustMph, code = c.code, isDay = c.isDay,
                rainState = rain?.state,
                rainEventMillis = event,
                rainHeavy = rain?.heavy ?: false,
                rainLight = rain?.light ?: false,
                rainSnow = rain?.snow ?: false,
                rainHorizonMillis = rain?.let { now + it.horizonMinutes * 60_000L },
                points = b.nowcast?.points.orEmpty()
                    .filter { it.endMillis > now }
                    .map { Triple(it.startMillis, it.endMillis, it.mmPerHour) },
                hours = b.forecast.hours.filter { it.timeMillis >= now - 3_600_000L }.take(24)
                    .map { HourCell(it.timeMillis, it.tempC, it.code, it.isDay, it.precipProbability) },
                days = b.forecast.days.take(7).map { DayCell(it.dateMillis, it.code, it.maxC, it.minC, it.precipProbability) },
            )
        }
    }
}

private fun dataKey(location: String) = stringPreferencesKey("w_data_$location")

/** Widget caches are rewritten every few minutes, so they live apart from the settings store. */
private val Context.widgetStore by preferencesDataStore("mizzle_widgets")

suspend fun Context.widgetData(location: String): WidgetData? =
    widgetStore.data.first()[dataKey(location)]?.let { WidgetData.fromJson(it) }

suspend fun Context.saveWidgetData(location: String, d: WidgetData) {
    widgetStore.edit { it[dataKey(location)] = d.toJson() }
}
