package app.mizzle.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import app.mizzle.data.AccentChoice
import app.mizzle.data.Appearance
import app.mizzle.data.Mood
import app.mizzle.data.ThemeMode

object Accents {
    val Rain = Color(0xFF1E88FF)

    fun forMood(m: Mood): Color = when (m) {
        Mood.THUNDER -> Color(0xFF8E44FF)
        Mood.SNOW_NOW, Mood.SNOW_SOON -> Color(0xFF00B8D9)
        Mood.RAIN_NOW, Mood.DRIZZLE, Mood.RAIN_STOPPING, Mood.RAIN_SOON -> Rain
        Mood.SCORCHING -> Color(0xFFFF2D55)
        Mood.HOT -> Color(0xFFFF6B00)
        Mood.FREEZING -> Color(0xFF00A3FF)
        Mood.COLD -> Color(0xFF3D9BE9)
        Mood.WINDY -> Color(0xFF14B88A)
        Mood.FOG -> Color(0xFF8A8F98)
        Mood.LOVELY -> Color(0xFFFFB300)
        Mood.CLEAR_NIGHT -> Color(0xFF5C6BC0)
        Mood.GREY -> Color(0xFF7A8088)
        Mood.MEH -> Color(0xFF2EAD5B)
    }
}

/** Accent for a mood, respecting the user's accent choice. [fg] is used for "None". */
fun accentFor(mood: Mood, choice: AccentChoice, fg: Color): Color = when (choice) {
    AccentChoice.WEATHER -> Accents.forMood(mood)
    AccentChoice.MONO -> fg
    else -> Color(choice.argb!!)
}

fun isDark(mode: ThemeMode, system: Boolean) = when (mode) {
    ThemeMode.SYSTEM -> system
    ThemeMode.LIGHT -> false
    ThemeMode.DARK, ThemeMode.BLACK -> true
}

@Composable
fun MizzleTheme(appearance: Appearance = Appearance(), content: @Composable () -> Unit) {
    val dark = isDark(appearance.theme, isSystemInDarkTheme())
    val primary = appearance.accent.argb?.let { Color(it) } ?: Accents.Rain
    val scheme = when {
        appearance.theme == ThemeMode.BLACK -> darkColorScheme(
            background = Color.Black, surface = Color.Black,
            onBackground = Color.White, onSurface = Color.White,
            surfaceVariant = Color(0xFF141414), onSurfaceVariant = Color(0xFF9A9A9A),
            primary = primary, secondaryContainer = Color(0xFF2A2A2A),
        )
        dark -> darkColorScheme(
            background = Color(0xFF111111), surface = Color(0xFF111111),
            onBackground = Color.White, onSurface = Color.White,
            surfaceVariant = Color(0xFF1E1E1E), onSurfaceVariant = Color(0xFFAAAAAA),
            primary = primary,
        )
        else -> lightColorScheme(
            background = Color(0xFFF4F4F2), surface = Color(0xFFF4F4F2),
            onBackground = Color(0xFF111111), onSurface = Color(0xFF111111),
            surfaceVariant = Color(0xFFE9E9E6), onSurfaceVariant = Color(0xFF777777),
            primary = primary,
        )
    }
    MaterialTheme(colorScheme = scheme) {
        // Surface sets the default text colour, so text is readable in every theme.
        Surface(Modifier.fillMaxSize(), color = scheme.background, contentColor = scheme.onBackground) {
            content()
        }
    }
}
