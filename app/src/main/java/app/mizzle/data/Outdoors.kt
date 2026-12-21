package app.mizzle.data

import java.time.Instant
import java.time.ZoneOffset
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt

enum class Drying { DRY, PARTLY, NO }

/** Whether washing will dry outside, and the dry daylight spell to use ([start] and [end] are null for NO). */
data class Washing(val drying: Drying, val start: Long? = null, val end: Long? = null, val tomorrow: Boolean = false, val gusty: Boolean = false)

/** The best two hours to be outside. */
data class Outing(val start: Long, val end: Long, val feelsC: Double, val dry: Boolean, val tomorrow: Boolean)

object Outdoors {
    private const val HOUR = 3_600_000L

    /** Drying "units" a normal load needs: about 2 hours on a warm breezy day, 4 to 5 on a mild one, never in damp cold. */
    private const val LOAD = 3.0

    /** Rough drying power for an hour: how thirsty the air is, helped along by wind. */
    internal fun dryingPower(h: Hour): Double {
        val saturation = 0.6108 * exp(17.27 * h.tempC / (h.tempC + 237.3))
        val deficit = saturation * (1 - h.humidity.coerceIn(0, 100) / 100.0)
        return deficit * (0.5 + h.windMph.coerceAtMost(25.0) / 10)
    }

    /** Hours paired with whether rain is likely in them. Hourly rain is the total for the hour before its time stamp. */
    private fun withRain(hours: List<Hour>, nowcast: Nowcast?): List<Pair<Hour, Boolean>> = hours.mapIndexed { i, h ->
        val after = hours.getOrNull(i + 1)
        val end = h.timeMillis + HOUR
        val soon = nowcast?.points.orEmpty().any { it.mmPerHour >= Rain.WET && it.startMillis < end && it.endMillis > h.timeMillis }
        h to (soon || (after?.precipMm ?: 0.0) >= 0.1 || (after?.precipProbability ?: 0) >= 50)
    }

    fun washing(f: Forecast, nowcast: Nowcast?, now: Long): Washing {
        val zone = ZoneOffset.ofTotalSeconds(f.utcOffsetSeconds)
        fun date(t: Long) = Instant.ofEpochMilli(t).atOffset(zone).toLocalDate()
        val today = date(now)
        val live = nowcast?.let { n -> n.copy(points = n.points.filter { it.endMillis > now }) }
        val hours = withRain(f.hours, live).filter { it.first.timeMillis + HOUR > now }

        // Unbroken dry daylight spells, today and tomorrow.
        val spells = ArrayList<MutableList<Hour>>()
        var open = false
        for ((h, wet) in hours) {
            if (date(h.timeMillis) > today.plusDays(1)) break
            if (wet || !h.isDay) { open = false; continue }
            if (!open) spells += mutableListOf<Hour>()
            open = true
            spells.last() += h
        }
        fun power(s: List<Hour>) = s.sumOf { h ->
            val left = (h.timeMillis + HOUR - max(now, h.timeMillis)).toDouble() / HOUR
            dryingPower(h) * left
        }
        fun result(s: List<Hour>, d: Drying) = Washing(
            d, max(now, s.first().timeMillis), s.last().timeMillis + HOUR,
            tomorrow = date(s.first().timeMillis) != today, gusty = s.any { it.gustMph >= 40 },
        )
        // A full dry today beats a full dry tomorrow, which beats half a dry today.
        spells.firstOrNull { power(it) >= LOAD }?.let { return result(it, Drying.DRY) }
        spells.filter { power(it) >= LOAD / 2 }.maxByOrNull { power(it) }?.let { return result(it, Drying.PARTLY) }
        return Washing(Drying.NO)
    }

    fun bestOuting(f: Forecast, nowcast: Nowcast?, now: Long): Outing? {
        val zone = ZoneOffset.ofTotalSeconds(f.utcOffsetSeconds)
        fun at(t: Long) = Instant.ofEpochMilli(t).atOffset(zone)
        val today = at(now).toLocalDate()
        val live = nowcast?.let { n -> n.copy(points = n.points.filter { it.endMillis > now }) }
        val hours = withRain(f.hours, live)
        fun score(p: Pair<Hour, Boolean>): Double {
            val h = p.first
            return (if (p.second) -40.0 else 0.0) - (h.precipProbability ?: 0) / 10.0 - abs(h.feelsLikeC - 18) -
                max(0.0, h.gustMph - 20) / 2 - max(0.0, h.uv - 6) * 2 - (if (h.isDay) 0.0 else 6.0)
        }
        fun best(day: java.time.LocalDate): Outing? = hours.zipWithNext().filter { (a, b) ->
            val t = at(a.first.timeMillis)
            // The hour in progress only counts while there's most of it left.
            t.toLocalDate() == day && t.hour in 7..19 && a.first.timeMillis > now - HOUR / 3 && b.first.timeMillis - a.first.timeMillis == HOUR
        }.maxByOrNull { (a, b) -> score(a) + score(b) }?.let { (a, b) ->
            Outing(
                max(now, a.first.timeMillis), b.first.timeMillis + HOUR, (a.first.feelsLikeC + b.first.feelsLikeC) / 2,
                dry = !a.second && !b.second, tomorrow = day != today,
            )
        }
        return best(today) ?: best(today.plusDays(1))
    }

    /** "4° colder than this time yesterday", or null without yesterday's readings. */
    fun comparedWithYesterday(yesterday: List<Pair<Long, Double>>, tempC: Double, now: Long): String? {
        val then = now - 24 * HOUR
        val (t, was) = yesterday.minByOrNull { abs(it.first - then) } ?: return null
        if (abs(t - then) > HOUR) return null
        val diff = (tempC - was).roundToInt()
        return when {
            diff == 0 -> "About the same as this time yesterday"
            diff > 0 -> "$diff° warmer than this time yesterday"
            else -> "${-diff}° colder than this time yesterday"
        }
    }

    // ---------- Wording ----------

    fun washingText(w: Washing, sweary: Boolean, now: Long, time: (Long) -> String): Pair<String, String> {
        val peg = if (w.gusty) (if (sweary) " Gusty as hell, so use every bloody peg." else " Gusty, so use plenty of pegs.") else ""
        val soon = w.start != null && w.start <= now + 15 * 60_000L
        val from = w.start?.let { (if (w.tomorrow) "tomorrow from " else "at ") + time(it) }.orEmpty()
        val until = w.end?.let(time).orEmpty()
        return when (w.drying) {
            Drying.DRY ->
                if (soon) (if (sweary) "Get the bloody washing out" else "Get the washing out now") to "Good drying until $until.$peg"
                else (if (sweary) "Washing out $from. Not before, dickhead" else "Washing out $from") to "Good drying until $until.$peg"
            Drying.PARTLY ->
                (if (sweary) "It'll only half bloody dry" else "It'll only half dry") to
                    "Best spell: ${if (w.tomorrow) "tomorrow, " else ""}${w.start?.let(time)} to $until. Finish it indoors.$peg"
            Drying.NO -> (if (sweary) "Keep your pants indoors. It's shit out" else "Keep the washing in") to
                "No decent drying weather today or tomorrow."
        }
    }

    fun outingText(o: Outing, sweary: Boolean, time: (Long) -> String): Pair<String, String> {
        val slot = "${if (o.tomorrow) "Tomorrow, " else ""}${time(o.start)} to ${time(o.end)}"
        val feels = "Feels like ${o.feelsC.roundToInt()}°"
        return slot to when {
            o.dry -> if (sweary) "$feels and dry. Shift your arse." else "$feels and dry. Best time for a walk or a run."
            sweary -> "$feels. Probably wet, but the least shit option."
            else -> "$feels. Probably wet, but the best of the bunch."
        }
    }
}
