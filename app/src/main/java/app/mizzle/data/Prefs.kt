package app.mizzle.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

val Context.dataStore by preferencesDataStore("mizzle")

object Keys {
    val TOMORROW_KEY = stringPreferencesKey("tomorrow_key")
    val SWEARY = booleanPreferencesKey("unlocked") // deliberately bland name
    val ALERTS = booleanPreferencesKey("alerts")
    val LAT = doublePreferencesKey("lat")
    val LON = doublePreferencesKey("lon")
    val PLACE = stringPreferencesKey("place")
    val AREA = stringPreferencesKey("area")

    /** The ongoing notification that counts down to rain starting or stopping. */
    val LIVE_RAIN = booleanPreferencesKey("live_rain")

    /** "STATE:millis" of the last countdown swiped away, so it isn't put straight back. */
    val LIVE_DISMISSED = stringPreferencesKey("w_live_dismissed")

    val SEEN_WARNINGS = stringSetPreferencesKey("seen_warnings")

    /** When a widget tap started a refresh (millis); absent when idle. Treated as stale after [WIDGET_REFRESH_TIMEOUT_MS]. */
    val WIDGET_REFRESH_SINCE = longPreferencesKey("w_refresh_since")

    /** When the background check last loaded the weather (millis), so the alarm and WorkManager don't both run it. */
    val LAST_CHECK = longPreferencesKey("last_check")
}

data class Settings(
    val tomorrowKey: String,
    val sweary: Boolean,
    val alerts: Boolean,
    val lat: Double?,
    val lon: Double?,
    val place: String?,
    val area: String?,
    val liveRain: Boolean = true,
    val words: Words = Words(),
)

private fun Preferences.toSettings() = Settings(
    tomorrowKey = this[Keys.TOMORROW_KEY].orEmpty(),
    sweary = this[Keys.SWEARY] ?: false,
    alerts = this[Keys.ALERTS] ?: true,
    lat = this[Keys.LAT],
    lon = this[Keys.LON],
    place = this[Keys.PLACE],
    area = this[Keys.AREA],
    liveRain = this[Keys.LIVE_RAIN] ?: true,
    words = Words(
        shuffle = this[WordKeys.SHUFFLE] ?: 0L,
        loved = this[WordKeys.LOVED].orEmpty(),
        banned = this[WordKeys.BANNED].orEmpty(),
    ),
)

fun Context.settingsFlow(): Flow<Settings> = dataStore.data.map { it.toSettings() }

suspend fun Context.settings(): Settings = dataStore.data.first().toSettings()

suspend fun Context.prefs(): Preferences = dataStore.data.first()

suspend fun Context.editPrefs(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
    dataStore.edit { block(it) }
}

/** A tap-triggered refresh that has not finished by now is assumed lost, so the widget stops saying "Updating…". */
const val WIDGET_REFRESH_TIMEOUT_MS = 60_000L
