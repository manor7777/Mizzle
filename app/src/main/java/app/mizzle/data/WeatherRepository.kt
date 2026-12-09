package app.mizzle.data

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

object WeatherRepository {
    /** Fetches everything in parallel. Only the main forecast is required; the rest degrade quietly. */
    suspend fun load(lat: Double, lon: Double, tomorrowKey: String): WeatherBundle = coroutineScope {
        val forecast = async { OpenMeteo.forecast(lat, lon) }
        val nowcast = async { nowcast(lat, lon, tomorrowKey) }
        val warnings = async { runCatching { Warnings.fetch() }.getOrDefault(emptyList()) }
        val air = async { runCatching { AirQualityApi.fetch(lat, lon) }.getOrNull() }
        WeatherBundle(forecast.await(), nowcast.await(), warnings.await(), System.currentTimeMillis(), air.await())
    }

    /**
     * Tomorrow.io (if there's a key) gives minute-by-minute rain for the first hour; the Met Office
     * 15-minute data carries on after that, out to about 6 hours.
     */
    private suspend fun nowcast(lat: Double, lon: Double, key: String): Nowcast? = coroutineScope {
        val om = async { runCatching { OpenMeteo.nowcast(lat, lon) }.getOrNull() }
        val tm = if (key.isNotBlank()) async { runCatching { Tomorrow.nowcast(lat, lon, key) }.getOrNull() } else null
        val t = tm?.await()
        val o = om.await()
        when {
            t == null -> o
            o == null -> t
            else -> {
                val end = t.points.maxOf { it.endMillis }
                val rest = o.points.filter { it.endMillis > end }.map { if (it.startMillis < end) it.copy(startMillis = end) else it }
                Nowcast(t.points + rest, "Tomorrow.io, then Met Office", 1)
            }
        }
    }
}
