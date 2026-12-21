package app.mizzle.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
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
import androidx.glance.layout.ContentScale
import androidx.glance.LocalContext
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
import app.mizzle.R
import app.mizzle.data.AccentChoice
import app.mizzle.data.Appearance
import app.mizzle.data.Copy
import app.mizzle.data.HeadlineFont
import app.mizzle.data.Keys
import app.mizzle.data.RainState
import app.mizzle.data.ThemeMode
import app.mizzle.data.Words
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
        val s = context.settings()
        val ap = context.appearanceFlow().first()
        val since = context.prefs()[Keys.WIDGET_REFRESH_SINCE]
        val refreshing = since != null && System.currentTimeMillis() - since in 0 until app.mizzle.data.WIDGET_REFRESH_TIMEOUT_MS
        provideContent { WidgetContent(cfg, data, s.sweary, s.words, ap, refreshing) }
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
        WidgetTheme.CLEAR, WidgetTheme.NEBULA -> Palette(ColorProvider(Color.Transparent), ColorProvider(Color.White), ColorProvider(Color(0xFFE0E0E0)))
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
private fun WidgetContent(cfg: WidgetConfig, d: WidgetData?, sweary: Boolean, words: Words, ap: Appearance, refreshing: Boolean) {
    val size = LocalSize.current
    val w = size.width.value
    val h = size.height.value
    val pal = palette(cfg, ap)
    val tap = if (cfg.tap == TapAction.REFRESH) actionRunCallback<RefreshAction>() else actionStartActivity<MainActivity>()
    val scale = cfg.text.scale
    val now = System.currentTimeMillis()

    val density = LocalContext.current.resources.displayMetrics.density
    val rainColor = if (d?.rainSnow == true) Color(0xFF00B8D9) else Accents.Rain
    val graphOn = d != null && cfg.showRainBars && d.points.isNotEmpty() && w >= 130 && h >= 70

    Box(GlanceModifier.fillMaxSize().background(pal.bg).cornerRadius(20.dp).clickable(tap)) {
        if (cfg.theme == WidgetTheme.NEBULA) {
            Image(
                provider = ImageProvider(R.drawable.widget_nebula),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = GlanceModifier.fillMaxSize(),
            )
            // Brightness slider: 100% shows the nebula as is; lower dims it so text stands out.
            val dim = (100 - cfg.opacity.coerceIn(0, 100)) / 100f * 0.85f
            if (dim > 0f) Box(GlanceModifier.fillMaxSize().background(ColorProvider(Color.Black.copy(alpha = dim)))) {}
        }
        Box(GlanceModifier.fillMaxSize()) {
        if (d == null) {
            Text(
                if (refreshing) "Updating…" else "Open Mizzle or tap to load the weather.",
                style = TextStyle(color = pal.fg, fontSize = (13 * scale).sp),
                modifier = GlanceModifier.padding(12.dp),
            )
            return@Box
        }

        val minutes = d.rainEventMillis?.let { ((it - now) / 60_000L).toInt().coerceAtLeast(1) }
        val line = Copy.pick(d.mood, sweary, minutes, d.tempC, d.gustMph, now, words)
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
            Row(GlanceModifier.fillMaxSize().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.CenterHorizontally) {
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
        // Keep a strip free for the rain graph so text gives way before it does.
        val reserve = if (graphOn) 30f else 0f
        budget -= reserve
        val dateH = 22f * scale
        val showDate = cfg.showDate && budget >= 76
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
        val rainLine = cfg.showRainSentence && rainText(d, now) != null && budget >= 14 * scale
        if (rainLine) budget -= 20 * scale
        val subLine = cfg.showSubtitle && cfg.showHeadline && budget >= 14 * scale
        if (subLine) budget -= 16 * scale
        val hourlyShown = cfg.showHourly && d.hours.isNotEmpty() && budget >= 70 * scale
        if (hourlyShown) budget -= 70 * scale
        val dailyRows = if (cfg.showDaily) min(d.days.size, (budget / (24 * scale)).toInt()) else 0

        // Whatever height the text leaves free at the bottom is where the rain graph lives.
        val room = budget + reserve + 12f
        val labelsOn = graphOn && room >= 44
        if (graphOn) {
            // Plenty of room: graph sits below the text. Cramped: a faint, flatter graph behind it.
            val faint = room < 24
            Image(
                provider = ImageProvider(rainBackdrop(d, now, cfg.rainMinutes, w, h, density, rainColor.toArgb(), labelsOn, room.coerceAtLeast(0f), faint)),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = GlanceModifier.fillMaxSize(),
            )
        }
        if (labelsOn) {
            Box(GlanceModifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 5.dp), contentAlignment = Alignment.BottomStart) {
                RainLabels(cfg.rainMinutes, pal)
            }
        }

        Column(GlanceModifier.fillMaxSize().padding(12.dp)) {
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
            if (hourlyShown) Hourly(d, w, scale, pal)
            if (dailyRows > 0) Daily(d, dailyRows, scale, pal)
        }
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
private fun RainLabels(rangeMin: Int, pal: Palette) {
    val labels = when (rangeMin) {
        60 -> listOf("Now", "+30m", "+1h")
        120 -> listOf("Now", "+1h", "+2h")
        180 -> listOf("Now", "+1h", "+2h", "+3h")
        else -> listOf("Now", "+2h", "+4h", "+6h")
    }
    Row(GlanceModifier.fillMaxWidth()) {
        labels.forEachIndexed { i, l ->
            Text(
                l,
                style = TextStyle(color = pal.muted, fontSize = 10.sp),
                modifier = if (i < labels.lastIndex) GlanceModifier.defaultWeight() else GlanceModifier,
            )
        }
    }
}

/**
 * Smooth filled rain-intensity curve drawn to a bitmap that sits behind the widget's text.
 * It costs no layout space, so the text can use the whole widget.
 */
private fun rainBackdrop(d: WidgetData, now: Long, rangeMin: Int, wDp: Float, hDp: Float, density: Float, color: Int, labels: Boolean, roomDp: Float, faint: Boolean): Bitmap {
    val k = min(density, 640f / max(wDp, hDp)).coerceAtLeast(0.5f)
    val W = (wDp * k).roundToInt().coerceAtLeast(2)
    val H = (hDp * k).roundToInt().coerceAtLeast(2)
    val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    // Round the bottom corners to match the widget.
    val clip = Path().apply { addRoundRect(RectF(0f, 0f, W.toFloat(), H.toFloat()), 20f * k, 20f * k, Path.Direction.CW) }
    c.clipPath(clip)

    val base = H - (if (labels) 22f else 8f) * k
    // Fit the curve into the free space under the text; if there's hardly any, keep it low and faint.
    val maxH = if (faint) (H * 0.3f).coerceAtMost(base - 4f * k)
    else (roomDp * k - (if (labels) 26f else 10f) * k).coerceIn(10f * k, H * 0.62f).coerceAtMost(base - 4f * k)
    val alphaScale = if (faint) 0.45f else 1f
    val n = 48
    val raw = bars(d, now, rangeMin, n)
    // Light smoothing so it reads as a curve rather than steps.
    val v = raw.indices.map { i ->
        val a = raw.getOrElse(i - 1) { raw[i] }; val b = raw[i]; val cc = raw.getOrElse(i + 1) { raw[i] }
        (a + 2 * b + cc) / 4.0
    }
    val xs = FloatArray(n) { it * W / (n - 1f) }
    val ys = FloatArray(n) { i ->
        val x = v[i]
        val frac = if (x < 0.05) 0f else max(sqrt(min(x, 6.0) / 6.0).toFloat(), 0.06f)
        base - maxH * frac
    }

    val line = Path()
    line.moveTo(xs[0], ys[0])
    for (i in 1 until n) {
        val mx = (xs[i - 1] + xs[i]) / 2f
        val my = (ys[i - 1] + ys[i]) / 2f
        line.quadTo(xs[i - 1], ys[i - 1], mx, my)
    }
    line.lineTo(xs[n - 1], ys[n - 1])
    val fill = Path(line).apply { lineTo(W.toFloat(), H.toFloat()); lineTo(0f, H.toFloat()); close() }

    val top = ys.min()
    val wet = top < base - 1f
    if (wet) {
        c.drawPath(fill, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, top, 0f, H.toFloat(), (color and 0x00FFFFFF) or ((0x88 * alphaScale).toInt() shl 24), (color and 0x00FFFFFF) or ((0x10 * alphaScale).toInt() shl 24), Shader.TileMode.CLAMP)
        })
        c.drawPath(line, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2f * k; strokeCap = Paint.Cap.ROUND
            this.color = (color and 0x00FFFFFF) or ((0xF0 * alphaScale).toInt() shl 24)
        })
    }
    // Hour gridlines and baseline.
    val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = (color and 0x00FFFFFF) or ((0x30 * alphaScale).toInt() shl 24); strokeWidth = 1f * k }
    var m = 60
    while (m < rangeMin) {
        val x = W * m / rangeMin.toFloat()
        c.drawLine(x, base - maxH * 0.35f, x, base, grid)
        m += 60
    }
    c.drawLine(0f, base, W.toFloat(), base, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = (color and 0x00FFFFFF) or ((0x50 * alphaScale).toInt() shl 24); strokeWidth = 1f * k })
    return bmp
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
