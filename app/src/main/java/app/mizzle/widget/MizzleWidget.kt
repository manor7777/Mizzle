package app.mizzle.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.mizzle.MainActivity
import app.mizzle.data.AccentChoice
import app.mizzle.data.Appearance
import app.mizzle.data.Copy
import app.mizzle.data.HeadlineFont
import app.mizzle.data.Keys
import app.mizzle.data.RainState
import app.mizzle.data.ThemeMode
import app.mizzle.data.appearanceFlow
import app.mizzle.data.prefs
import app.mizzle.data.settings
import app.mizzle.ui.Accents
import app.mizzle.ui.Glyph
import app.mizzle.ui.glyphBitmap
import app.mizzle.ui.glyphFor
import app.mizzle.ui.glyphForMood
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JTextStyle
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import androidx.glance.color.ColorProvider as DayNight

class MizzleWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val cfg = context.widgetConfig(appWidgetId)
        val data = context.widgetData(cfg.locationKey)
        val sweary = context.settings().sweary
        val ap = context.appearanceFlow().first()
        val refreshing = context.prefs()[Keys.WIDGET_REFRESHING] == true
        provideContent { WidgetContent(cfg, data, sweary, ap, refreshing) }
    }
}

class MizzleWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MizzleWidget()

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try { context.deleteWidgetConfigs(appWidgetIds) } finally { pending.finish() }
        }
    }
}

private class Palette(val bg: ColorProvider, val fg: ColorProvider, val muted: ColorProvider)

private fun palette(cfg: WidgetConfig, ap: Appearance): Palette {
    val a = cfg.opacity.coerceIn(0, 100) / 100f
    val light = Triple(Color(0xFFF4F4F2), Color(0xFF111111), Color(0xFF6F6F6F))
    val dark = Triple(Color(0xFF1A1A1A), Color.White, Color(0xFFAAAAAA))
    val black = Triple(Color.Black, Color.White, Color(0xFF9A9A9A))
    fun fixed(t: Triple<Color, Color, Color>) =
        Palette(ColorProvider(t.first.copy(alpha = a)), ColorProvider(t.second), ColorProvider(t.third))
    fun dayNight(d: Triple<Color, Color, Color>, n: Triple<Color, Color, Color>) = Palette(
        DayNight(d.first.copy(alpha = a), n.first.copy(alpha = a)),
        DayNight(d.second, n.second),
        DayNight(d.third, n.third),
    )
    return when (cfg.theme) {
        WidgetTheme.LIGHT -> fixed(light)
        WidgetTheme.DARK -> fixed(dark)
        WidgetTheme.BLACK -> fixed(black)
        WidgetTheme.CLEAR -> Palette(ColorProvider(Color.Transparent), ColorProvider(Color.White), ColorProvider(Color(0xFFE0E0E0)))
        WidgetTheme.APP -> when (ap.theme) {
            ThemeMode.SYSTEM -> dayNight(light, dark)
            ThemeMode.LIGHT -> fixed(light)
            ThemeMode.DARK -> fixed(dark)
            ThemeMode.BLACK -> fixed(black)
        }
    }
}

private val HHMM = DateTimeFormatter.ofPattern("HH:mm")
private val DATE_LONG = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.UK)
private val DATE_SHORT = DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK)

private fun rainText(d: WidgetData, now: Long): String? {
    val state = d.rainState ?: return null
    val zone = ZoneOffset.ofTotalSeconds(d.utcOffsetSeconds)
    fun t(ms: Long) = Instant.ofEpochMilli(ms).atOffset(zone).format(HHMM)
    val what = (when { d.rainHeavy -> "Heavy "; d.rainLight -> "Light "; else -> "" } + if (d.rainSnow) "snow" else "rain")
        .replaceFirstChar { it.uppercase() }
    val ev = d.rainEventMillis
    return when (state) {
        RainState.DRY -> d.rainHorizonMillis?.let { "Dry until at least ${t(it)}" } ?: "Dry for now"
        RainState.STARTING -> if (ev == null || now >= ev) "$what now" else "$what from ${t(ev)}"
        RainState.STOPPING -> if (ev == null || now >= ev) "Dry now" else "$what until ${t(ev)}"
        RainState.RAINING -> d.rainHorizonMillis?.let { "$what until at least ${t(it)}" } ?: "$what now"
    }
}

/** Resample rain slices into [n] equal bars over the range (max per bar). */
private fun bars(d: WidgetData, now: Long, rangeMin: Int, n: Int): List<Double> {
    val span = rangeMin * 60_000L / n
    return (0 until n).map { i ->
        val s = now + i * span
        val e = s + span
        d.points.filter { it.second > s && it.first < e }.maxOfOrNull { it.third } ?: 0.0
    }
}

private fun headlineFamily(f: HeadlineFont) = when (f) {
    HeadlineFont.SANS -> FontFamily.SansSerif
    HeadlineFont.SERIF -> FontFamily.Serif
    HeadlineFont.MONO -> FontFamily.Monospace
    HeadlineFont.CONDENSED -> FontFamily("sans-serif-condensed")
}

@Composable
private fun WidgetContent(cfg: WidgetConfig, d: WidgetData?, sweary: Boolean, ap: Appearance, refreshing: Boolean) {
    val size = LocalSize.current
    val w = size.width.value
    val h = size.height.value
    val pal = palette(cfg, ap)
    val tap = if (cfg.tap == TapAction.REFRESH) actionRunCallback<RefreshAction>() else actionStartActivity<MainActivity>()
    val scale = cfg.text.scale
    val now = System.currentTimeMillis()

    Box(
        GlanceModifier.fillMaxSize().background(pal.bg).cornerRadius(20.dp).clickable(tap).padding(12.dp),
    ) {
        if (d == null) {
            Text(
                if (refreshing) "Updating…" else "Open Mizzle or tap to load the weather.",
                style = TextStyle(color = pal.fg, fontSize = (13 * scale).sp),
            )
            return@Box
        }

        val minutes = d.rainEventMillis?.let { ((it - now) / 60_000L).toInt().coerceAtLeast(1) }
        val line = Copy.pick(d.mood, sweary, minutes, d.tempC, d.gustMph, now)
        val accentColor = when (ap.accent) {
            AccentChoice.WEATHER -> Accents.forMood(d.mood)
            AccentChoice.MONO -> null
            else -> Color(ap.accent.argb!!)
        }
        val accent = accentColor?.let { ColorProvider(it) } ?: pal.fg
        val glyph = glyphForMood(d.mood, app.mizzle.data.Current(d.tempC, d.feelsC, d.code, 0.0, d.gustMph, 0, d.isDay))
        val zone = ZoneOffset.ofTotalSeconds(d.utcOffsetSeconds)
        val updated = if (refreshing) "Updating…" else Instant.ofEpochMilli(d.updatedMillis).atOffset(zone).format(HHMM)

        // Tiny: icon + temperature (+ rain time if it fits).
        if (w < 130 || h < 70) {
            Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.CenterHorizontally) {
                GlyphImage(glyph, pal.fg, (min(w, h) * 0.45f).coerceIn(20f, 40f).dp)
                Column(GlanceModifier.padding(start = 8.dp)) {
                    Text("${d.tempC.roundToInt()}°", style = TextStyle(color = accent, fontSize = (22 * scale).sp, fontWeight = FontWeight.Bold))
                    if (w >= 150 || h >= 90) {
                        val sub = if (cfg.showRainSentence) rainText(d, now) else null
                        Text(sub ?: Copy.plain(line.headline), style = TextStyle(color = pal.muted, fontSize = (11 * scale).sp), maxLines = 2)
                    }
                }
            }
            return@Box
        }

        // Height budget (dp) decides what fits, in priority order.
        var budget = h - 24f
        val dateH = 22f * scale
        val showDate = cfg.showDate && budget >= 90
        if (showDate) budget -= dateH
        val headerH = 26f
        val headSize = ((w / 13f).coerceIn(15f, 30f) * scale)
        val headLine = headSize * 1.2f
        val showHeader = cfg.showTempPlace || cfg.showUpdated
        if (showHeader) budget -= headerH
        val headLines = if (!cfg.showHeadline) 0 else when {
            budget >= headLine * 3 + 140 -> 3
            budget >= headLine * 2 -> 2
            else -> 1
        }
        budget -= headLines * headLine
        val rainLine = cfg.showRainSentence && rainText(d, now) != null && budget >= 18 * scale
        if (rainLine) budget -= 20 * scale
        val subLine = cfg.showSubtitle && cfg.showHeadline && budget >= 18 * scale
        if (subLine) budget -= 18 * scale
        val barsShown = cfg.showRainBars && d.points.isNotEmpty() && budget >= 54
        if (barsShown) budget -= 54
        val hourlyShown = cfg.showHourly && d.hours.isNotEmpty() && budget >= 70 * scale
        if (hourlyShown) budget -= 70 * scale
        val dailyRows = if (cfg.showDaily) min(d.days.size, (budget / (24 * scale)).toInt()) else 0

        Column(GlanceModifier.fillMaxSize()) {
            if (showDate) {
                // Drawn from the clock at render time, so it's right whenever the widget redraws.
                val today = Instant.ofEpochMilli(now).atOffset(zone).format(if (w >= 230) DATE_LONG else DATE_SHORT)
                Text(
                    today,
                    style = TextStyle(color = pal.fg, fontSize = (15 * scale).sp, fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    modifier = GlanceModifier.fillMaxWidth().height(dateH.dp),
                )
            }
            if (showHeader) {
                Row(GlanceModifier.fillMaxWidth().height(headerH.dp), verticalAlignment = Alignment.CenterVertically) {
                    GlyphImage(glyph, pal.fg, 22.dp)
                    if (cfg.showTempPlace) {
                        Text(
                            "  ${d.tempC.roundToInt()}°",
                            style = TextStyle(color = accent, fontSize = (16 * scale).sp, fontWeight = FontWeight.Bold),
                        )
                        Text(
                            "  ${d.place}",
                            style = TextStyle(color = pal.muted, fontSize = (13 * scale).sp),
                            maxLines = 1,
                            modifier = GlanceModifier.defaultWeight(),
                        )
                    } else {
                        Box(GlanceModifier.defaultWeight()) {}
                    }
                    if (cfg.showUpdated) Text(updated, style = TextStyle(color = pal.muted, fontSize = (11 * scale).sp))
                }
            }
            if (headLines > 0) {
                Text(
                    Copy.plain(line.headline),
                    style = TextStyle(color = pal.fg, fontSize = headSize.sp, fontWeight = FontWeight.Bold, fontFamily = headlineFamily(ap.font)),
                    maxLines = headLines,
                )
            }
            if (subLine) {
                Text(Copy.plain(line.sub), style = TextStyle(color = pal.muted, fontSize = (12 * scale).sp), maxLines = 1)
            }
            if (rainLine) {
                Text(
                    rainText(d, now)!!,
                    style = TextStyle(color = ColorProvider(if (d.rainSnow) Color(0xFF00B8D9) else Accents.Rain), fontSize = (13 * scale).sp, fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    modifier = GlanceModifier.padding(top = 2.dp),
                )
            }
            if (barsShown) RainBars(d, now, cfg.rainMinutes, w, pal)
            if (hourlyShown) Hourly(d, w, scale, pal)
            if (dailyRows > 0) Daily(d, dailyRows, scale, pal)
        }
    }
}

@Composable
private fun GlyphImage(glyph: Glyph, tint: ColorProvider, size: Dp) {
    Image(
        provider = ImageProvider(glyphBitmap(glyph, Color.White, Color.Transparent, 64)),
        contentDescription = null,
        colorFilter = ColorFilter.tint(tint),
        modifier = GlanceModifier.size(size),
    )
}

@Composable
private fun RainBars(d: WidgetData, now: Long, rangeMin: Int, w: Float, pal: Palette) {
    val n = when { w >= 300 -> 24; w >= 200 -> 18; else -> 12 }
    val values = bars(d, now, rangeMin, n)
    val color = ColorProvider(if (d.rainSnow) Color(0xFF00B8D9) else Accents.Rain)
    val barH = 34f
    Column(GlanceModifier.fillMaxWidth().padding(top = 6.dp)) {
        // Widgets allow at most 10 children per row, so bars go in groups of 6.
        Row(GlanceModifier.fillMaxWidth().height(barH.dp), verticalAlignment = Alignment.Bottom) {
            values.chunked(6).forEach { group ->
                Row(GlanceModifier.defaultWeight().fillMaxHeight(), verticalAlignment = Alignment.Bottom) {
                    group.forEach { v ->
                        val frac = if (v < 0.2) 0f else max(sqrt(min(v, 8.0) / 8.0).toFloat(), 0.1f)
                        Box(GlanceModifier.defaultWeight().fillMaxHeight().padding(horizontal = 1.dp), contentAlignment = Alignment.BottomCenter) {
                            if (frac > 0f) Box(GlanceModifier.fillMaxWidth().height((barH * frac).dp).background(color).cornerRadius(2.dp)) {}
                            else Box(GlanceModifier.fillMaxWidth().height(1.dp).background(pal.muted)) {}
                        }
                    }
                }
            }
        }
        Row(GlanceModifier.fillMaxWidth()) {
            val labels = when (rangeMin) {
                60 -> listOf("Now", "+30", "+1h")
                120 -> listOf("Now", "+1h", "+2h")
                180 -> listOf("Now", "+1h", "+2h", "+3h")
                else -> listOf("Now", "+2h", "+4h", "+6h")
            }
            labels.forEachIndexed { i, l ->
                Text(
                    l,
                    style = TextStyle(color = pal.muted, fontSize = 10.sp),
                    modifier = if (i < labels.lastIndex) GlanceModifier.defaultWeight() else GlanceModifier,
                )
            }
        }
    }
}

@Composable
private fun Hourly(d: WidgetData, w: Float, scale: Float, pal: Palette) {
    val n = ((w - 24) / 50f).toInt().coerceIn(3, 8)
    val zone = ZoneOffset.ofTotalSeconds(d.utcOffsetSeconds)
    val now = System.currentTimeMillis()
    val hours = d.hours.filter { it.t >= now - 3_600_000L }.take(n)
    Row(GlanceModifier.fillMaxWidth().padding(top = 8.dp)) {
        hours.forEach { c ->
            Column(GlanceModifier.defaultWeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(Instant.ofEpochMilli(c.t).atOffset(zone).format(DateTimeFormatter.ofPattern("HH")), style = TextStyle(color = pal.muted, fontSize = (11 * scale).sp))
                GlyphImage(glyphFor(c.code, c.isDay), pal.fg, (22 * scale).dp)
                Text("${c.temp.roundToInt()}°", style = TextStyle(color = pal.fg, fontSize = (13 * scale).sp, fontWeight = FontWeight.Bold))
            }
        }
    }
}

@Composable
private fun Daily(d: WidgetData, rows: Int, scale: Float, pal: Palette) {
    val zone = ZoneOffset.ofTotalSeconds(d.utcOffsetSeconds)
    Column(GlanceModifier.fillMaxWidth().padding(top = 6.dp)) {
        d.days.take(rows).forEachIndexed { i, c ->
            val name = if (i == 0) "Today" else Instant.ofEpochMilli(c.t).atOffset(zone).dayOfWeek.getDisplayName(JTextStyle.SHORT, Locale.UK)
            Row(GlanceModifier.fillMaxWidth().height((24 * scale).dp), verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = TextStyle(color = pal.fg, fontSize = (13 * scale).sp), modifier = GlanceModifier.defaultWeight())
                Text(
                    c.pp?.takeIf { it >= 10 }?.let { "$it%  " } ?: "",
                    style = TextStyle(color = ColorProvider(Accents.Rain), fontSize = (11 * scale).sp),
                )
                GlyphImage(glyphFor(c.code, true), pal.fg, (18 * scale).dp)
                Text("  ${c.min.roundToInt()}°", style = TextStyle(color = pal.muted, fontSize = (13 * scale).sp), modifier = GlanceModifier.width((34 * scale).dp))
                Text("${c.max.roundToInt()}°", style = TextStyle(color = pal.fg, fontSize = (13 * scale).sp, fontWeight = FontWeight.Bold), modifier = GlanceModifier.width((30 * scale).dp))
            }
        }
    }
}
