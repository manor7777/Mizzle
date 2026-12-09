package app.mizzle.work

import android.content.Context
import app.mizzle.data.Copy
import app.mizzle.data.Copy.AlertKind
import app.mizzle.data.Keys
import app.mizzle.data.Rain
import app.mizzle.data.RainState
import app.mizzle.data.Settings
import app.mizzle.data.Warning
import app.mizzle.data.WarningLevel
import app.mizzle.data.WeatherBundle
import app.mizzle.data.editPrefs
import app.mizzle.data.prefs
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

object Alerts {
    private const val HOUR = 3_600_000L
    private val hhmm = DateTimeFormatter.ofPattern("HH:mm")

    suspend fun evaluate(ctx: Context, b: WeatherBundle, s: Settings) {
        val now = System.currentTimeMillis()
        val p = ctx.prefs()
        val zone = ZoneOffset.ofTotalSeconds(b.forecast.utcOffsetSeconds)
        val local = Instant.ofEpochMilli(now).atOffset(zone)
        val today = local.toLocalDate().toString()
        val hour = local.hour

        // Rain / snow about to start.
        val rain = Rain.summarise(b.nowcast, now)
        val mins = rain?.minutes
        if (rain != null && rain.state == RainState.STARTING && mins != null && mins <= 45) {
            val key = if (rain.snow) Keys.LAST_SNOW_ALERT else Keys.LAST_RAIN_ALERT
            if (now - (p[key] ?: 0L) > 3 * HOUR) {
                val startAt = Instant.ofEpochMilli(now + mins * 60_000L).atOffset(zone).format(hhmm)
                val vars = mapOf(
                    "m" to mins.coerceAtLeast(1).toString(),
                    "time" to startAt,
                    "i" to when { rain.heavy -> "Heavy"; rain.light -> "Light"; else -> "Moderate" },
                )
                val kind = if (rain.snow) AlertKind.SNOW else AlertKind.RAIN
                Notifier.show(ctx, kind.ordinal + 1, Copy.alert(kind, s.sweary, vars, now))
                ctx.editPrefs { it[key] = now }
            }
        }

        // Heat: morning heads-up.
        val todayMax = b.forecast.days.firstOrNull()?.maxC
        if (hour in 7..11 && todayMax != null && todayMax >= 27.0 && p[Keys.HEAT_DAY] != today) {
            val line = Copy.alert(AlertKind.HEAT, s.sweary, mapOf("t" to todayMax.roundToInt().toString()), now)
            Notifier.show(ctx, AlertKind.HEAT.ordinal + 1, line)
            ctx.editPrefs { it[Keys.HEAT_DAY] = today }
        }

        // Frost: evening heads-up for the night ahead.
        val overnightMin = b.forecast.hours.filter { it.timeMillis in now..(now + 15 * HOUR) }.minOfOrNull { it.tempC }
        if (hour in 16..21 && overnightMin != null && overnightMin <= 0.0 && p[Keys.FROST_DAY] != today) {
            val line = Copy.alert(AlertKind.FROST, s.sweary, mapOf("t" to overnightMin.roundToInt().toString()), now)
            Notifier.show(ctx, AlertKind.FROST.ordinal + 1, line)
            ctx.editPrefs { it[Keys.FROST_DAY] = today }
        }

        // Wind: big gusts in the next 6 hours.
        val gust = b.forecast.hours.filter { it.timeMillis in now..(now + 6 * HOUR) }.maxOfOrNull { it.gustMph }
        if (gust != null && gust >= 45.0 && now - (p[Keys.LAST_WIND_ALERT] ?: 0L) > 8 * HOUR) {
            val line = Copy.alert(AlertKind.WIND, s.sweary, mapOf("g" to gust.roundToInt().toString()), now)
            Notifier.show(ctx, AlertKind.WIND.ordinal + 1, line)
            ctx.editPrefs { it[Keys.LAST_WIND_ALERT] = now }
        }

        // Met Office warnings that look relevant and haven't been shown yet.
        if (b.warnings.isNotEmpty()) {
            val seen = p[Keys.SEEN_WARNINGS] ?: emptySet()
            b.warnings.filter { it.id !in seen && isRelevant(it, s) }.take(3).forEach { w ->
                val line = Copy.alert(
                    AlertKind.WARNING, s.sweary,
                    mapOf("title" to w.title, "body" to w.description.take(300)), now,
                )
                Notifier.show(ctx, 1000 + (w.id.hashCode() and 0xffff), line)
            }
            val updated = (seen + b.warnings.map { it.id }).toList().takeLast(60).toSet()
            ctx.editPrefs { it[Keys.SEEN_WARNINGS] = updated }
        }
    }

    private val countries = setOf("england", "scotland", "wales", "northern ireland", "united kingdom", "uk")

    fun isRelevant(w: Warning, s: Settings): Boolean {
        val words = listOfNotNull(s.place, s.area)
            .flatMap { it.split(",") }
            .map { it.trim().lowercase().removePrefix("city of ").removePrefix("greater ") }
            .filter { it.length >= 3 && it !in countries }
        if (words.isEmpty()) return w.level != WarningLevel.YELLOW
        val text = (w.title + " " + w.description).lowercase()
        return words.any { text.contains(it) }
    }
}
