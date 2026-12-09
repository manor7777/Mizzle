package app.mizzle.data

import android.content.Context
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

data class Place(val name: String, val region: String, val lat: Double, val lon: Double) {
    val key get() = "%.3f,%.3f".format(java.util.Locale.US, lat, lon)
}

/** Open-Meteo geocoding: free, no key. UK results first. */
object PlaceSearch {
    suspend fun search(query: String): List<Place> {
        val q = query.trim()
        if (q.length < 2) return emptyList()
        val url = "https://geocoding-api.open-meteo.com/v1/search?name=${URLEncoder.encode(q, "UTF-8")}" +
            "&count=15&language=en&format=json"
        val res = JSONObject(Http.get(url)).optJSONArray("results") ?: return emptyList()
        val places = (0 until res.length()).map { i ->
            val o = res.getJSONObject(i)
            val cc = o.optString("country_code")
            val parts = listOf(o.optString("admin2"), o.optString("admin1"), if (cc == "GB") "" else o.optString("country"))
                .filter { it.isNotBlank() && it != o.optString("name") }
                .distinct()
            Triple(cc == "GB", i, Place(o.getString("name"), parts.joinToString(", "), o.getDouble("latitude"), o.getDouble("longitude")))
        }
        return places.sortedWith(compareBy({ !it.first }, { it.second })).map { it.third }
    }
}

private val RECENT = stringPreferencesKey("recent_places_v1")

fun Context.recentPlacesFlow(): Flow<List<Place>> = dataStore.data.map { p ->
    runCatching {
        val a = JSONArray(p[RECENT] ?: "[]")
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            Place(o.getString("n"), o.optString("r"), o.getDouble("lat"), o.getDouble("lon"))
        }
    }.getOrDefault(emptyList())
}

private fun List<Place>.toJson() = JSONArray().also { a ->
    forEach { a.put(JSONObject().put("n", it.name).put("r", it.region).put("lat", it.lat).put("lon", it.lon)) }
}.toString()

suspend fun Context.addRecentPlace(place: Place, current: List<Place>) {
    val list = (listOf(place) + current.filter { it.key != place.key }).take(10)
    editPrefs { it[RECENT] = list.toJson() }
}

suspend fun Context.removeRecentPlace(place: Place, current: List<Place>) {
    editPrefs { it[RECENT] = current.filter { p -> p.key != place.key }.toJson() }
}

private val SAVED = stringPreferencesKey("saved_places_v1")

/** Bookmarked places, in the order they were saved. */
fun Context.savedPlacesFlow(): Flow<List<Place>> = dataStore.data.map { p ->
    runCatching {
        val a = JSONArray(p[SAVED] ?: "[]")
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            Place(o.getString("n"), o.optString("r"), o.getDouble("lat"), o.getDouble("lon"))
        }
    }.getOrDefault(emptyList())
}

suspend fun Context.toggleSavedPlace(place: Place, current: List<Place>) {
    val list = if (current.any { it.key == place.key }) current.filter { it.key != place.key } else current + place
    editPrefs { it[SAVED] = list.toJson() }
}
