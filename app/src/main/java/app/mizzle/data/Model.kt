package app.mizzle.data

/** One slice of the short-term rain forecast. Times are epoch millis. */
data class NowcastPoint(
    val startMillis: Long,
    val endMillis: Long,
    /** Precipitation intensity in mm per hour. */
    val mmPerHour: Double,
    val snow: Boolean,
)

fun Nowcast.within(nowMillis: Long, minutes: Int): Nowcast =
    copy(points = points.filter { it.endMillis > nowMillis && it.startMillis < nowMillis + minutes * 60_000L })

data class Nowcast(
    val points: List<NowcastPoint>,
    /** Human-readable source, shown in the app. */
    val source: String,
    /** Width of each slice in minutes (1 for Tomorrow.io, 15 for Open-Meteo). */
    val resolutionMinutes: Int,
)

data class Current(
    val tempC: Double,
    val feelsLikeC: Double,
    val code: Int,
    val windMph: Double,
    val gustMph: Double,
    val humidity: Int,
    val isDay: Boolean,
    val uv: Double? = null,
    val pressureHpa: Double? = null,
    val visibilityM: Double? = null,
    val cloudCover: Int? = null,
)

data class Hour(
    val timeMillis: Long,
    val tempC: Double,
    val code: Int,
    val precipProbability: Int?,
    val precipMm: Double,
    val windMph: Double,
    val gustMph: Double,
    val isDay: Boolean,
    val feelsLikeC: Double = tempC,
    val uv: Double = 0.0,
    val snowCm: Double = 0.0,
    val humidity: Int = 0,
)

data class Day(
    val dateMillis: Long,
    val code: Int,
    val maxC: Double,
    val minC: Double,
    val precipProbability: Int?,
    val precipMm: Double,
    val uvMax: Double?,
    val snowCm: Double = 0.0,
    val gustMaxMph: Double = 0.0,
    val sunriseMillis: Long? = null,
    val sunsetMillis: Long? = null,
)

enum class WarningLevel { YELLOW, AMBER, RED }

data class Warning(
    val id: String,
    val title: String,
    val description: String,
    val level: WarningLevel,
    val link: String?,
)

data class Forecast(
    val current: Current,
    val hours: List<Hour>,
    val days: List<Day>,
    val utcOffsetSeconds: Int,
)

/** European Air Quality Index (0-20 good, 20-40 fair, 40-60 moderate, 60-80 poor, 80-100 very poor, 100+ extremely poor). */
data class AirQuality(
    val current: Int?,
    /** (epoch millis, EAQI) for the coming hours. */
    val hourly: List<Pair<Long, Int>>,
    val pollen: List<PollenHour> = emptyList(),
)

/** Pollen grains per cubic metre for one hour: grass, tree (alder/birch) and weed (mugwort/ragweed). */
data class PollenHour(val t: Long, val grass: Double?, val tree: Double?, val weed: Double?)

val POLLEN_LEVELS = listOf("Low", "Moderate", "High", "Very high")

/** Rough UK bands (Met Office style): 0 low, 1 moderate, 2 high, 3 very high. */
private fun band(v: Double?, cuts: DoubleArray): Int = if (v == null) 0 else cuts.count { v >= it }

data class PollenReading(val level: Int, val type: String) {
    val label get() = POLLEN_LEVELS[level]
}

fun PollenHour.reading(): PollenReading {
    val g = band(grass, doubleArrayOf(30.0, 50.0, 150.0))
    val t = band(tree, doubleArrayOf(96.0, 207.0, 810.0))
    val w = band(weed, doubleArrayOf(20.0, 78.0, 267.0))
    val top = maxOf(g, t, w)
    val type = when (top) { g -> "grass"; t -> "tree"; else -> "weed" }
    return PollenReading(top, type)
}

/** The reading for the hour containing [now], or null when there's no pollen data (e.g. winter). */
fun AirQuality.pollenNow(now: Long): PollenReading? =
    pollen.lastOrNull { it.t <= now + 30 * 60_000L }?.takeIf { it.grass != null || it.tree != null || it.weed != null }?.reading()

data class WeatherBundle(
    val forecast: Forecast,
    val nowcast: Nowcast?,
    val warnings: List<Warning>,
    val fetchedAtMillis: Long,
    val air: AirQuality? = null,
    /** (epoch millis, temperature) for the last day, to compare with now. */
    val yesterday: List<Pair<Long, Double>> = emptyList(),
) {
    /** False when every answer came from a recent cache. */
    @Volatile var fromNetwork: Boolean = true

    /** The network error behind an old-cache answer, if there was one (for the background log). */
    @Volatile var lastError: String? = null
}

fun aqiLabel(v: Int): String = when {
    v < 20 -> "good"
    v < 40 -> "fair"
    v < 60 -> "moderate"
    v < 80 -> "poor"
    v < 100 -> "very poor"
    else -> "extremely poor"
}
