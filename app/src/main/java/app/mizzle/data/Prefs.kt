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

    val LAST_RAIN_ALERT = longPreferencesKey("last_rain_alert")
    val LAST_SNOW_ALERT = longPreferencesKey("last_snow_alert")
    val LAST_WIND_ALERT = longPreferencesKey("last_wind_alert")
    val HEAT_DAY = stringPreferencesKey("heat_day")
    val FROST_DAY = stringPreferencesKey("frost_day")
    val SEEN_WARNINGS = stringSetPreferencesKey("seen_warnings")

    val WIDGET_HEADLINE = stringPreferencesKey("w_headline")
    val WIDGET_SUB = stringPreferencesKey("w_sub")
    val WIDGET_TEMP = stringPreferencesKey("w_temp")
    val WIDGET_ACCENT = longPreferencesKey("w_accent")
}

data class Settings(
    val tomorrowKey: String,
    val sweary: Boolean,
    val alerts: Boolean,
    val lat: Double?,
    val lon: Double?,
    val place: String?,
    val area: String?,
)

private fun Preferences.toSettings() = Settings(
    tomorrowKey = this[Keys.TOMORROW_KEY].orEmpty(),
    sweary = this[Keys.SWEARY] ?: false,
    alerts = this[Keys.ALERTS] ?: true,
    lat = this[Keys.LAT],
    lon = this[Keys.LON],
    place = this[Keys.PLACE],
    area = this[Keys.AREA],
)

fun Context.settingsFlow(): Flow<Settings> = dataStore.data.map { it.toSettings() }

suspend fun Context.settings(): Settings = dataStore.data.first().toSettings()

suspend fun Context.prefs(): Preferences = dataStore.data.first()

suspend fun Context.editPrefs(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
    dataStore.edit { block(it) }
}
