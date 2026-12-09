package app.mizzle.data

import org.json.JSONObject
import java.net.URLEncoder
import java.time.Instant
import java.util.Locale

/** Optional: Tomorrow.io free plan gives 1-minute rain for the next hour. Needs a personal key. */
object Tomorrow {
    suspend fun nowcast(lat: Double, lon: Double, apiKey: String): Nowcast {
        val loc = String.format(Locale.US, "%.4f,%.4f", lat, lon)
        val url = "https://api.tomorrow.io/v4/weather/forecast?location=$loc" +
            "&timesteps=1m&units=metric&apikey=${URLEncoder.encode(apiKey.trim(), "UTF-8")}"
        return parse(JSONObject(Http.get(url, 5 * 60_000L)))
    }

    internal fun parse(json: JSONObject): Nowcast {
        val arr = json.getJSONObject("timelines").getJSONArray("minutely")
        val points = (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val v = o.getJSONObject("values")
            val start = Instant.parse(o.getString("time")).toEpochMilli()
            val total = v.optDouble("precipitationIntensity", 0.0).let { if (it.isNaN()) 0.0 else it }
            val rain = v.optDouble("rainIntensity", 0.0).let { if (it.isNaN()) 0.0 else it }
            val snow = v.optDouble("snowIntensity", 0.0).let { if (it.isNaN()) 0.0 else it }
            val sleet = v.optDouble("sleetIntensity", 0.0).let { if (it.isNaN()) 0.0 else it }
            val intensity = maxOf(total, rain + snow + sleet)
            NowcastPoint(start, start + 60_000, intensity, snow > 0 && snow >= rain)
        }
        if (points.isEmpty()) throw IllegalStateException("Tomorrow.io returned no minutely data")
        return Nowcast(points, "Tomorrow.io", 1)
    }
}
