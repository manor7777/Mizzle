package app.mizzle.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

object WeatherRepository {
    private const val MANUAL_HOLD_MS = 5 * 60_000L

    /** Fetches everything in parallel. Only the main forecast is required; the rest degrade quietly. */
    suspend fun load(
        rawLat: Double, rawLon: Double, tomorrowKey: String,
        force: Boolean = false, cacheOnly: Boolean = false,
    ): WeatherBundle {
        // Round to ~1 km so tiny GPS drift reuses the cache instead of hitting the APIs again.
        val lat = Math.round(rawLat * 100) / 100.0
        val lon = Math.round(rawLon * 100) / 100.0
        // A manual refresh accepts cache up to 5 minutes old (Tomorrow.io allowance); otherwise the per-API TTLs apply.
        val policy = HttpPolicy(maxTtlMs = if (force) MANUAL_HOLD_MS else Long.MAX_VALUE, cacheOnly = cacheOnly)
        return withContext(Dispatchers.Default + policy) { loadInner(lat, lon, tomorrowKey, policy) }
            .also { it.lastError = policy.lastError; it.fromNetwork = policy.usedNetwork }
    }

    private suspend fun loadInner(lat: Double, lon: Double, tomorrowKey: String, policy: HttpPolicy): WeatherBundle = coroutineScope {
        val forecast = async { OpenMeteo.forecast(lat, lon) }
        val nowcast = async { nowcast(lat, lon, tomorrowKey) }
        val warnings = async { attempt { Warnings.fetch() }.getOrDefault(emptyList()) }
        val air = async { attempt { AirQualityApi.fetch(lat, lon) }.getOrNull() }
        // Its own policy: a slightly old answer is fine here and must not mark the whole forecast as stale.
        val yesterday = async(HttpPolicy(cacheOnly = policy.cacheOnly)) { attempt { OpenMeteo.yesterday(lat, lon) }.getOrDefault(emptyList()) }
        WeatherBundle(forecast.await(), nowcast.await(), warnings.await(), policy.staleSince.get().takeIf { it > 0 } ?: System.currentTimeMillis(), air.await(), yesterday.await())
    }

    /**
     * Tomorrow.io (if there's a key) gives minute-by-minute rain for the first hour; the Met Office
     * 15-minute data carries on after that, out to about 6 hours.
     */
    private suspend fun nowcast(lat: Double, lon: Double, key: String): Nowcast? = coroutineScope {
        val om = async { attempt { OpenMeteo.nowcast(lat, lon) }.getOrNull() }
        val tm = if (key.isNotBlank()) async { attempt { Tomorrow.nowcast(lat, lon, key) }.getOrNull() } else null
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
