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

    private suspend fun nowcast(lat: Double, lon: Double, key: String): Nowcast? {
        if (key.isNotBlank()) {
            runCatching { Tomorrow.nowcast(lat, lon, key) }.getOrNull()?.let { return it }
        }
        return runCatching { OpenMeteo.nowcast(lat, lon) }.getOrNull()
    }
}
