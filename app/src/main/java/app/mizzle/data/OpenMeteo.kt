package app.mizzle.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Open-Meteo: free, no key. For the UK the short-range rain uses the Met Office
 * UKV 2 km model (`ukmo_seamless`) in 15-minute steps, falling back to Open-Meteo's
 * best-match blend if that model returns nothing.
 */
object OpenMeteo {
    private const val BASE = "https://api.open-meteo.com/v1/forecast"

    private fun coord(v: Double) = String.format(Locale.US, "%.4f", v)

    suspend fun forecast(lat: Double, lon: Double): Forecast {
        val url = "$BASE?latitude=${coord(lat)}&longitude=${coord(lon)}" +
            "&current=temperature_2m,apparent_temperature,weather_code,wind_speed_10m," +
            "wind_gusts_10m,relative_humidity_2m,is_day,uv_index,pressure_msl,visibility,cloud_cover" +
            "&hourly=temperature_2m,weather_code,precipitation_probability,precipitation," +
            "wind_speed_10m,wind_gusts_10m,is_day,apparent_temperature,uv_index,snowfall,relative_humidity_2m" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min," +
            "precipitation_probability_max,precipitation_sum,uv_index_max,snowfall_sum,wind_gusts_10m_max,sunrise,sunset" +
            "&forecast_hours=48&forecast_days=8&timezone=auto&timeformat=unixtime" +
            "&wind_speed_unit=mph"
        return parseForecast(JSONObject(Http.get(url, 5 * 60_000L)))
    }

    /** Hourly temperatures for the last 24 hours. */
    suspend fun yesterday(lat: Double, lon: Double): List<Pair<Long, Double>> {
        val url = "$BASE?latitude=${coord(lat)}&longitude=${coord(lon)}&hourly=temperature_2m" +
            "&past_hours=25&forecast_hours=1&timezone=auto&timeformat=unixtime"
        val h = JSONObject(Http.get(url, 2 * 60 * 60_000L)).getJSONObject("hourly")
        val times = h.getJSONArray("time")
        val temps = h.getJSONArray("temperature_2m")
        return (0 until times.length()).mapNotNull { i -> temps.dbl(i)?.let { times.getLong(i) * 1000 to it } }
    }

    suspend fun nowcast(lat: Double, lon: Double): Nowcast {
        val base = "$BASE?latitude=${coord(lat)}&longitude=${coord(lon)}" +
            "&minutely_15=precipitation,snowfall,temperature_2m" +
            "&past_minutely_15=1&forecast_minutely_15=25&timezone=auto&timeformat=unixtime"
        val ukmo = attempt { parseNowcast(JSONObject(Http.get("$base&models=ukmo_seamless", 5 * 60_000L)), "Met Office UKV via Open-Meteo") }
            .getOrNull()
        if (ukmo != null && ukmo.points.isNotEmpty()) return ukmo
        return parseNowcast(JSONObject(Http.get(base, 5 * 60_000L)), "Open-Meteo")
    }

    internal fun parseNowcast(json: JSONObject, source: String): Nowcast {
        val m = json.getJSONObject("minutely_15")
        val times = m.getJSONArray("time")
        val precip = m.optJSONArray("precipitation") ?: m.optJSONArray("precipitation_ukmo_seamless")
        val snow = m.optJSONArray("snowfall") ?: m.optJSONArray("snowfall_ukmo_seamless")
        val temp = m.optJSONArray("temperature_2m") ?: m.optJSONArray("temperature_2m_ukmo_seamless")
        val points = ArrayList<NowcastPoint>()
        for (i in 0 until times.length()) {
            val mm = precip.dbl(i) ?: continue // model has no data for this slot
            // Open-Meteo sums are for the preceding 15 minutes.
            val end = times.getLong(i) * 1000
            val start = end - 15 * 60_000
            val snowCm = snow.dbl(i) ?: 0.0
            val t = temp.dbl(i)
            val isSnow = mm > 0 && (snowCm > 0.0 || (t != null && t <= 0.5))
            points += NowcastPoint(start, end, mm * 4.0, isSnow)
        }
        return Nowcast(points, source, 15)
    }

    internal fun parseForecast(json: JSONObject): Forecast {
        val offset = json.optInt("utc_offset_seconds", 0)
        val c = json.getJSONObject("current")
        val current = Current(
            tempC = c.getDouble("temperature_2m"),
            feelsLikeC = c.optDouble("apparent_temperature", c.getDouble("temperature_2m")),
            code = c.optInt("weather_code", 0),
            windMph = c.optDouble("wind_speed_10m", 0.0),
            gustMph = c.optDouble("wind_gusts_10m", 0.0),
            humidity = c.optInt("relative_humidity_2m", 0),
            isDay = c.optInt("is_day", 1) == 1,
            uv = c.optDouble("uv_index").takeIf { !it.isNaN() },
            pressureHpa = c.optDouble("pressure_msl").takeIf { !it.isNaN() },
            visibilityM = c.optDouble("visibility").takeIf { !it.isNaN() },
            cloudCover = c.optDouble("cloud_cover").takeIf { !it.isNaN() }?.toInt(),
        )

        val h = json.getJSONObject("hourly")
        val ht = h.getJSONArray("time")
        val hours = (0 until ht.length()).map { i ->
            Hour(
                timeMillis = ht.getLong(i) * 1000,
                tempC = h.getJSONArray("temperature_2m").dbl(i) ?: 0.0,
                code = h.getJSONArray("weather_code").dbl(i)?.toInt() ?: 0,
                precipProbability = h.optJSONArray("precipitation_probability").dbl(i)?.toInt(),
                precipMm = h.optJSONArray("precipitation").dbl(i) ?: 0.0,
                windMph = h.optJSONArray("wind_speed_10m").dbl(i) ?: 0.0,
                gustMph = h.optJSONArray("wind_gusts_10m").dbl(i) ?: 0.0,
                isDay = (h.optJSONArray("is_day").dbl(i) ?: 1.0) == 1.0,
                feelsLikeC = h.optJSONArray("apparent_temperature").dbl(i) ?: (h.getJSONArray("temperature_2m").dbl(i) ?: 0.0),
                uv = h.optJSONArray("uv_index").dbl(i) ?: 0.0,
                snowCm = h.optJSONArray("snowfall").dbl(i) ?: 0.0,
                humidity = h.optJSONArray("relative_humidity_2m").dbl(i)?.toInt() ?: 0,
            )
        }

        val d = json.getJSONObject("daily")
        val dt = d.getJSONArray("time")
        val days = (0 until dt.length()).map { i ->
            Day(
                dateMillis = dt.getLong(i) * 1000,
                code = d.getJSONArray("weather_code").dbl(i)?.toInt() ?: 0,
                maxC = d.getJSONArray("temperature_2m_max").dbl(i) ?: 0.0,
                minC = d.getJSONArray("temperature_2m_min").dbl(i) ?: 0.0,
                precipProbability = d.optJSONArray("precipitation_probability_max").dbl(i)?.toInt(),
                precipMm = d.optJSONArray("precipitation_sum").dbl(i) ?: 0.0,
                uvMax = d.optJSONArray("uv_index_max").dbl(i),
                snowCm = d.optJSONArray("snowfall_sum").dbl(i) ?: 0.0,
                gustMaxMph = d.optJSONArray("wind_gusts_10m_max").dbl(i) ?: 0.0,
                sunriseMillis = d.optJSONArray("sunrise").dbl(i)?.let { (it * 1000).toLong() },
                sunsetMillis = d.optJSONArray("sunset").dbl(i)?.let { (it * 1000).toLong() },
            )
        }
        return Forecast(current, hours, days, offset)
    }
}

object AirQualityApi {
    suspend fun fetch(lat: Double, lon: Double): AirQuality {
        val url = "https://air-quality-api.open-meteo.com/v1/air-quality?latitude=${String.format(Locale.US, "%.4f", lat)}" +
            "&longitude=${String.format(Locale.US, "%.4f", lon)}&current=european_aqi&hourly=european_aqi,alder_pollen,birch_pollen,grass_pollen,mugwort_pollen,ragweed_pollen" +
            "&forecast_hours=48&timezone=auto&timeformat=unixtime"
        val json = JSONObject(Http.get(url, 30 * 60_000L))
        val cur = json.optJSONObject("current")?.let { c -> if (c.isNull("european_aqi")) null else c.optInt("european_aqi") }
        val h = json.optJSONObject("hourly")
        val times = h?.optJSONArray("time")
        val vals = h?.optJSONArray("european_aqi")
        val hourly = if (times == null) emptyList() else (0 until times.length()).mapNotNull { i ->
            vals.dbl(i)?.let { times.getLong(i) * 1000 to it.toInt() }
        }
        fun arr(n: String) = h?.optJSONArray(n)
        val alder = arr("alder_pollen"); val birch = arr("birch_pollen"); val grass = arr("grass_pollen")
        val mug = arr("mugwort_pollen"); val rag = arr("ragweed_pollen")
        fun mx(a: Double?, b: Double?) = if (a == null) b else if (b == null) a else maxOf(a, b)
        val pollen = if (times == null) emptyList() else (0 until times.length()).map { i ->
            PollenHour(times.getLong(i) * 1000, grass.dbl(i), mx(alder.dbl(i), birch.dbl(i)), mx(mug.dbl(i), rag.dbl(i)))
        }
        return AirQuality(cur, hourly, pollen)
    }
}

/** Null-safe read of a possibly-null number in a JSON array. */
internal fun JSONArray?.dbl(i: Int): Double? {
    if (this == null || i >= length() || isNull(i)) return null
    val v = optDouble(i)
    return if (v.isNaN()) null else v
}
