package app.mizzle.work

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import app.mizzle.data.AlertConfig
import app.mizzle.data.Copy
import app.mizzle.data.Copy.AlertKind
import app.mizzle.data.CustomRule
import app.mizzle.data.Hour
import app.mizzle.data.Keys
import app.mizzle.data.Line
import app.mizzle.data.Rain
import app.mizzle.data.RainState
import app.mizzle.data.RuleKind
import app.mizzle.data.Scope
import app.mizzle.data.Settings
import app.mizzle.data.Warning
import app.mizzle.data.ALL_DAYS
import app.mizzle.data.RuleSetting
import app.mizzle.data.dayOn
import app.mizzle.data.pollenNow
import app.mizzle.data.POLLEN_LEVELS
import app.mizzle.data.reading
import app.mizzle.data.WarningLevel
import app.mizzle.data.WeatherBundle
import app.mizzle.data.aqiLabel
import app.mizzle.data.editPrefs
import app.mizzle.data.formatNumber
import app.mizzle.data.prefs
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Runs every ~15 minutes from [AlertWorker]. Timed alerts fire on the first run at or after
 * their time (up to 4 hours late, e.g. if the phone was off, even past midnight), once per day.
 * "Whenever" alerts use a cooldown so they don't nag.
 */
class AlertEngine(
    private val ctx: Context,
    private val b: WeatherBundle,
    private val s: Settings,
    private val cfg: AlertConfig,
    private val p: Preferences,
    private val now: Long = System.currentTimeMillis(),
) {
    private val zone = ZoneOffset.ofTotalSeconds(b.forecast.utcOffsetSeconds)
    private val local = Instant.ofEpochMilli(now).atOffset(zone)
    private val today: LocalDate = local.toLocalDate()
    private val minuteOfDay = local.hour * 60 + local.minute
    private val writes = HashMap<String, String>()

    /** Warning ids that need no further attention; ones we had no room to notify about stay unseen. */
    var handledWarnings: Set<String> = b.warnings.map { it.id }.toSet()
        private set

    private fun firedKey(id: String) = stringPreferencesKey("fired_$id")
    private fun fired(id: String): String? = writes[id] ?: p[firedKey(id)]
    private fun mark(id: String, v: String) { writes[id] = v }

    /** The day whose timed alert is due now (today, or yesterday if running late past midnight), else null. */
    private fun due(id: String, time: Int?, days: Int = ALL_DAYS): LocalDate? =
        dueOccurrence(today, minuteOfDay, time, fired(id), days)

    private fun due(id: String, r: RuleSetting) = due(id, r.time, r.days)

    private fun cooledDown(id: String, hours: Int): Boolean =
        now - (fired(id)?.toLongOrNull() ?: 0L) > hours * HOUR

    private fun hhmm(t: Long) = Instant.ofEpochMilli(t).atOffset(zone).format(HHMM)
    private fun dateOf(h: Hour) = Instant.ofEpochMilli(h.timeMillis).atOffset(zone).toLocalDate()
    private fun hourOf(h: Hour) = Instant.ofEpochMilli(h.timeMillis).atOffset(zone).hour

    private fun daytime(date: LocalDate) = b.forecast.hours.filter {
        dateOf(it) == date && hourOf(it) in 7..21 && it.timeMillis >= now - HOUR
    }
    private fun next(hours: Int) = b.forecast.hours.filter { it.timeMillis in (now - HOUR)..(now + hours * HOUR) }

    /** The rule's settings if it's on and allowed to run today, else null. */
    private fun rule(k: RuleKind) = cfg.of(k).takeIf { it.enabled && dayOn(it.days, today.dayOfWeek.value) }

    /** A timed rule's settings if it's on. [due] checks the day, which may be yesterday's when it's running late. */
    private fun timed(k: RuleKind) = cfg.of(k).takeIf { it.enabled }

    private fun notify(id: Int, kind: AlertKind, vars: Map<String, String>) =
        Notifier.show(ctx, id, Copy.alert(kind, s.sweary, vars, now))

    suspend fun run() {
        builtIns()
        cfg.custom.filter { it.enabled }.forEach { custom(it) }
        if (writes.isNotEmpty()) ctx.editPrefs { e -> writes.forEach { (k, v) -> e[firedKey(k)] = v } }
    }

    private fun builtIns() {
        val days = b.forecast.days

        // Daily forecast
        timed(RuleKind.DAILY)?.let { r ->
            val d = days.firstOrNull() ?: return@let
            val on = due("DAILY", r)
            if (on != null) {
                val day = daytime(today)
                val wet = day.firstOrNull { (it.precipProbability ?: 0) >= 50 }
                val rainBit = when {
                    wet != null -> "Rain likely from around ${hhmm(wet.timeMillis)} (${d.precipProbability ?: 0}%)."
                    (d.precipProbability ?: 0) >= 30 -> "Might rain (${d.precipProbability}%)."
                    else -> "Staying dry."
                }
                val gust = day.maxOfOrNull { it.gustMph } ?: 0.0
                val windBit = if (gust >= 30) " Gusts to ${gust.roundToInt()} mph." else ""
                val uvBit = if ((d.uvMax ?: 0.0) >= 5) " UV ${d.uvMax!!.roundToInt()}." else ""
                notify(10, AlertKind.DAILY, mapOf(
                    "max" to d.maxC.roundToInt().toString(),
                    "min" to d.minC.roundToInt().toString(),
                    "summary" to rainBit + windBit + uvBit,
                ))
                mark("DAILY", on.toString())
            }
        }

        // Rain / snow about to start
        rule(RuleKind.PRECIP)?.let { r ->
            val rain = Rain.summarise(b.nowcast, now) ?: return@let
            val mins = rain.minutes ?: return@let
            val lead = (r.threshold ?: 30.0).toInt()
            if (rain.state == RainState.STARTING && mins <= lead) {
                val id = if (rain.snow) "SNOW_SOON" else "RAIN_SOON"
                if (cooledDown(id, 3)) {
                    notify(
                        if (rain.snow) 12 else 11,
                        if (rain.snow) AlertKind.SNOW else AlertKind.RAIN,
                        mapOf(
                            "m" to mins.coerceAtLeast(1).toString(),
                            "time" to hhmm(now + mins * 60_000L),
                            "i" to when { rain.heavy -> "Heavy"; rain.light -> "Light"; else -> "Moderate" },
                        ),
                    )
                    mark(id, now.toString())
                }
            }
        }

        // Rain about to stop
        rule(RuleKind.RAIN_STOP)?.let { r ->
            val rain = Rain.summarise(b.nowcast, now) ?: return@let
            val mins = rain.minutes ?: return@let
            if (rain.state == RainState.STOPPING && mins <= (r.threshold ?: 15.0).toInt() && cooledDown("RAIN_STOP", 2)) {
                notify(23, AlertKind.RAIN_STOP, mapOf("m" to mins.coerceAtLeast(1).toString(), "time" to hhmm(now + mins * 60_000L)))
                mark("RAIN_STOP", now.toString())
            }
        }

        // Thunderstorms in the next 3 hours
        if (rule(RuleKind.THUNDER) != null && cooledDown("THUNDER", 6)) {
            next(3).firstOrNull { it.code in 95..99 }?.let { h ->
                notify(13, AlertKind.THUNDER, mapOf("time" to hhmm(h.timeMillis)))
                mark("THUNDER", now.toString())
            }
        }

        // Umbrella
        timed(RuleKind.UMBRELLA)?.let { r ->
            val on = due("UMBRELLA", r) ?: return@let
            val day = daytime(today)
            val peak = day.maxByOrNull { it.precipProbability ?: 0 } ?: return@let
            val pp = peak.precipProbability ?: 0
            if (pp >= (r.threshold ?: 60.0)) {
                notify(14, AlertKind.UMBRELLA, mapOf("p" to pp.toString(), "time" to hhmm(peak.timeMillis)))
            }
            mark("UMBRELLA", on.toString())
        }

        // Frost tonight
        timed(RuleKind.FROST)?.let { r ->
            val on = due("FROST", r) ?: return@let
            val low = b.forecast.hours.filter { it.timeMillis in now..(now + 15 * HOUR) }.minOfOrNull { it.tempC }
            if (low != null && low <= (r.threshold ?: 0.0)) {
                notify(15, AlertKind.FROST, mapOf("t" to low.roundToInt().toString()))
            }
            mark("FROST", on.toString())
        }

        // Freezing all day
        timed(RuleKind.FREEZING_DAY)?.let { r ->
            val on = due("FREEZING_DAY", r) ?: return@let
            val high = daytime(today).maxOfOrNull { it.tempC } ?: days.firstOrNull()?.maxC
            if (high != null && high <= (r.threshold ?: 0.0)) {
                notify(16, AlertKind.FREEZING_DAY, mapOf("t" to high.roundToInt().toString()))
            }
            mark("FREEZING_DAY", on.toString())
        }

        // High winds in the next 6 hours
        rule(RuleKind.WIND)?.let { r ->
            if (!cooledDown("WIND", 8)) return@let
            val peak = next(6).maxByOrNull { it.gustMph } ?: return@let
            if (peak.gustMph >= (r.threshold ?: 45.0)) {
                notify(17, AlertKind.WIND, mapOf("g" to peak.gustMph.roundToInt().toString(), "time" to hhmm(peak.timeMillis)))
                mark("WIND", now.toString())
            }
        }

        // Hot day
        timed(RuleKind.HOT_DAY)?.let { r ->
            val on = due("HOT_DAY", r) ?: return@let
            val max = days.firstOrNull()?.maxC ?: return@let
            if (max >= (r.threshold ?: 27.0)) notify(18, AlertKind.HOT_DAY, mapOf("t" to max.roundToInt().toString()))
            mark("HOT_DAY", on.toString())
        }

        // Heatwave: 3+ days in a row at or above the threshold. Once per heatwave.
        timed(RuleKind.HEATWAVE)?.let { r ->
            val on = due("HEATWAVE_CHECK", r) ?: return@let
            mark("HEATWAVE_CHECK", on.toString())
            val thr = r.threshold ?: 25.0
            var start = -1
            var len = 0
            var i = 0
            while (i < days.size) {
                if (days[i].maxC >= thr) {
                    var j = i
                    while (j < days.size && days[j].maxC >= thr) j++
                    if (j - i >= 3) { start = i; len = j - i; break }
                    i = j
                } else i++
            }
            if (start < 0) return@let
            val startDate = Instant.ofEpochMilli(days[start].dateMillis).atOffset(zone).toLocalDate()
            // Treat a heatwave continuing from yesterday's alert as the same one.
            val last = fired("HEATWAVE")?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            if (last != null && !startDate.isAfter(last.plusDays(len.toLong()))) return@let
            val dayName = when (start) {
                0 -> "today"
                1 -> "tomorrow"
                else -> startDate.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.UK)
            }
            notify(19, AlertKind.HEATWAVE, mapOf("day" to dayName, "n" to len.toString(), "t" to formatNumber(thr)))
            mark("HEATWAVE", startDate.toString())
        }

        // Sunscreen
        timed(RuleKind.SUNSCREEN)?.let { r ->
            val on = due("SUNSCREEN", r) ?: return@let
            val peak = daytime(today).maxByOrNull { it.uv }
            val uv = peak?.uv ?: days.firstOrNull()?.uvMax ?: return@let
            if (uv >= (r.threshold ?: 6.0)) {
                notify(20, AlertKind.SUNSCREEN, mapOf("uv" to uv.roundToInt().toString(), "time" to (peak?.let { hhmm(it.timeMillis) } ?: "midday")))
            }
            mark("SUNSCREEN", on.toString())
        }

        // Air quality
        timed(RuleKind.AIR)?.let { r ->
            val on = due("AIR", r) ?: return@let
            val air = b.air ?: return@let
            val upcoming = air.hourly.filter { (t, _) -> t in now..(now + 14 * HOUR) }
            val peak = upcoming.maxByOrNull { it.second }
            val v = peak?.second ?: air.current ?: return@let
            if (v >= (r.threshold ?: 60.0)) {
                notify(21, AlertKind.AIR, mapOf("aqi" to v.toString(), "label" to aqiLabel(v), "time" to (peak?.let { hhmm(it.first) } ?: "now")))
            }
            mark("AIR", on.toString())
        }

        // Pollen
        timed(RuleKind.POLLEN)?.let { r ->
            val on = due("POLLEN", r) ?: return@let
            val air = b.air ?: return@let
            val peak = air.pollen.filter { it.t in (now - HOUR)..(now + 12 * HOUR) }.maxByOrNull { it.reading().level }
            val reading = peak?.reading()
            if (peak != null && reading != null && reading.level >= (r.threshold ?: 2.0).toInt()) {
                notify(24, AlertKind.POLLEN, mapOf("level" to POLLEN_LEVELS[reading.level].lowercase(), "type" to reading.type.replaceFirstChar { it.uppercase() }, "time" to hhmm(peak.t)))
            }
            mark("POLLEN", on.toString())
        }

        // Snow day tomorrow
        timed(RuleKind.SNOW_DAY)?.let { r ->
            val on = due("SNOW_DAY", r) ?: return@let
            val tomorrow = days.getOrNull(1) ?: return@let
            if (tomorrow.snowCm >= (r.threshold ?: 1.0)) {
                notify(22, AlertKind.SNOW_DAY, mapOf("cm" to formatNumber(Math.round(tomorrow.snowCm * 10) / 10.0)))
            }
            mark("SNOW_DAY", on.toString())
        }

        // Met Office warnings
        if (cfg.of(RuleKind.SEVERE).enabled && b.warnings.isNotEmpty()) {
            val seen = p[Keys.SEEN_WARNINGS] ?: emptySet()
            val fresh = b.warnings.filter { it.id !in seen && isRelevant(it, s) }
            fresh.take(MAX_WARNINGS).forEach { w ->
                notify(warningNotificationId(w.id), AlertKind.WARNING, mapOf("title" to w.title, "body" to w.description.take(300)))
            }
            handledWarnings = handledWarnings - fresh.drop(MAX_WARNINGS).map { it.id }.toSet()
        }
    }

    private fun custom(r: CustomRule) {
        val id = "C_${r.id}"
        // For timed rules, the day the alert belongs to (yesterday's if it's running late past midnight).
        val on = if (r.scope == Scope.NEXT_12H) null else due(id, r.time, r.days) ?: return
        val hours = when (r.scope) {
            Scope.NEXT_12H -> if (dayOn(r.days, today.dayOfWeek.value) && cooledDown(id, 12)) next(12) else return
            Scope.TODAY -> daytime(on!!)
            Scope.TOMORROW -> daytime(on!!.plusDays(1))
        }
        if (on != null) mark(id, on.toString())
        val values = hours.mapNotNull { h -> r.metric.of(h, b.air)?.let { h to it } }
        val hit = if (r.above) values.filter { it.second >= r.value }.maxByOrNull { it.second }
        else values.filter { it.second <= r.value }.minByOrNull { it.second }
        hit ?: return
        val (h, v) = hit
        val unit = r.metric.unit.let { if (it.isEmpty()) "" else if (it.startsWith("°")) it else " $it" }
        val whenText = when (r.scope) {
            Scope.TOMORROW -> "tomorrow around ${hhmm(h.timeMillis)}"
            else -> "around ${hhmm(h.timeMillis)}"
        }
        val detail = "${r.metric.label} ${if (r.above) "up to" else "down to"} ${formatNumber(Math.round(v * 10) / 10.0)}$unit $whenText."
        notify(customNotificationId(r.id), AlertKind.CUSTOM, mapOf("name" to r.name, "detail" to detail))
        if (r.scope == Scope.NEXT_12H) mark(id, now.toString())
    }

    companion object {
        private const val HOUR = 3_600_000L
        private const val MAX_WARNINGS = 3
        private val HHMM = DateTimeFormatter.ofPattern("HH:mm")
    }
}

object Alerts {
    suspend fun evaluate(ctx: Context, b: WeatherBundle, s: Settings, cfg: AlertConfig) {
        val p = ctx.prefs()
        val engine = AlertEngine(ctx, b, s, cfg, p)
        engine.run()
        if (b.warnings.isNotEmpty()) {
            val seen = p[Keys.SEEN_WARNINGS] ?: emptySet()
            // Forget warnings that have left the feed, so the list can't grow without bound.
            val current = b.warnings.map { it.id }.toSet()
            val updated = seen.filter { it in current }.toSet() + engine.handledWarnings
            ctx.editPrefs { it[Keys.SEEN_WARNINGS] = updated }
        }
    }

    fun test(ctx: Context, sweary: Boolean): Line {
        val line = Copy.alert(AlertKind.TEST, sweary, emptyMap(), System.currentTimeMillis())
        Notifier.show(ctx, 999, line)
        return line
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
    // Whole words only, so "Ely" doesn't match "likely" or "Ware" "aware".
    return words.any { Regex("(?<!\\p{L})" + Regex.escape(it) + "(?!\\p{L})").containsMatchIn(text) }
}
