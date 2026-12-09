package app.mizzle.data

/** One slice of the short-term rain forecast. Times are epoch millis. */
data class NowcastPoint(
    val startMillis: Long,
    val endMillis: Long,
    /** Precipitation intensity in mm per hour. */
    val mmPerHour: Double,
    val snow: Boolean,
)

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
)

data class Day(
    val dateMillis: Long,
    val code: Int,
    val maxC: Double,
    val minC: Double,
    val precipProbability: Int?,
    val precipMm: Double,
    val uvMax: Double?,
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

data class WeatherBundle(
    val forecast: Forecast,
    val nowcast: Nowcast?,
    val warnings: List<Warning>,
    val fetchedAtMillis: Long,
)
