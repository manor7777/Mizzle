package app.mizzle.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark"), BLACK("Black") }

enum class AccentChoice(val label: String, val argb: Long?) {
    WEATHER("Weather", null),
    BLUE("Blue", 0xFF1E88FF),
    PINK("Pink", 0xFFFF2D55),
    ORANGE("Orange", 0xFFFF6B00),
    GREEN("Green", 0xFF2EAD5B),
    PURPLE("Purple", 0xFF8E44FF),
    MONO("None", null),
}

enum class HeadlineSize(val label: String, val scale: Float) { SMALL("Small", 0.78f), MEDIUM("Medium", 1f), LARGE("Large", 1.18f) }

enum class HeadlineFont(val label: String) { SANS("Sans"), SERIF("Serif"), MONO("Mono"), CONDENSED("Condensed") }

enum class Section(val label: String) {
    RAIN("Rain chart"),
    OUTSIDE("Washing line and best time out"),
    WARNINGS("Met Office warnings"),
    HOURLY("Hourly forecast"),
    DAILY("7-day forecast"),
    DETAILS("Details (humidity, UV, sunrise…)"),
    RADAR("Radar button"),
}

data class Appearance(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val accent: AccentChoice = AccentChoice.WEATHER,
    val headlineSize: HeadlineSize = HeadlineSize.MEDIUM,
    val font: HeadlineFont = HeadlineFont.SANS,
    val showSubtitle: Boolean = true,
    val compactHeader: Boolean = false,
    /** How far ahead the rain chart looks: 60, 120, 180 or 360 minutes. */
    val rainMinutes: Int = 180,
    /** How many hours in the hourly strip: 12, 24 or 48. */
    val hours: Int = 24,
    /** Sections in display order, with whether each is shown. */
    val sections: List<Pair<Section, Boolean>> = Section.values().map { it to true },
)

private val THEME = stringPreferencesKey("ap_theme")
private val ACCENT = stringPreferencesKey("ap_accent")
private val SIZE = stringPreferencesKey("ap_size")
private val FONT = stringPreferencesKey("ap_font")
private val SUBTITLE = booleanPreferencesKey("ap_subtitle")
private val COMPACT = booleanPreferencesKey("ap_compact")
private val RAIN_MIN = intPreferencesKey("ap_rain_min")
private val HOURS = intPreferencesKey("ap_hours")
private val SECTIONS = stringPreferencesKey("ap_sections")

private inline fun <reified T : Enum<T>> parse(v: String?, default: T): T =
    v?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: default

/** "RAIN,!WARNINGS,HOURLY": order, with ! for hidden. Unknown entries dropped; missing ones appended (the washing line goes under the rain chart). */
fun parseSections(s: String?): List<Pair<Section, Boolean>> {
    if (s.isNullOrBlank()) return Section.values().map { it to true }
    val parsed = s.split(",").mapNotNull { raw ->
        val hidden = raw.startsWith("!")
        runCatching { Section.valueOf(raw.removePrefix("!")) }.getOrNull()?.let { it to !hidden }
    }.distinctBy { it.first }
    val out = (parsed + Section.values().filter { sec -> parsed.none { it.first == sec } }.map { it to true }).toMutableList()
    if (parsed.none { it.first == Section.OUTSIDE }) {
        val card = out.first { it.first == Section.OUTSIDE }
        out.remove(card)
        out.add(out.indexOfFirst { it.first == Section.RAIN } + 1, card)
    }
    return out
}

fun encodeSections(list: List<Pair<Section, Boolean>>) =
    list.joinToString(",") { (s, shown) -> (if (shown) "" else "!") + s.name }

private fun Preferences.toAppearance() = Appearance(
    theme = parse(this[THEME], ThemeMode.SYSTEM),
    accent = parse(this[ACCENT], AccentChoice.WEATHER),
    headlineSize = parse(this[SIZE], HeadlineSize.MEDIUM),
    font = parse(this[FONT], HeadlineFont.SANS),
    showSubtitle = this[SUBTITLE] ?: true,
    compactHeader = this[COMPACT] ?: false,
    rainMinutes = this[RAIN_MIN] ?: 180,
    hours = this[HOURS] ?: 24,
    sections = parseSections(this[SECTIONS]),
)

fun Context.appearanceFlow(): Flow<Appearance> = dataStore.data.map { it.toAppearance() }

suspend fun Context.saveAppearance(a: Appearance) {
    editPrefs {
        it[THEME] = a.theme.name
        it[ACCENT] = a.accent.name
        it[SIZE] = a.headlineSize.name
        it[FONT] = a.font.name
        it[SUBTITLE] = a.showSubtitle
        it[COMPACT] = a.compactHeader
        it[RAIN_MIN] = a.rainMinutes
        it[HOURS] = a.hours
        it[SECTIONS] = encodeSections(a.sections)
    }
}
