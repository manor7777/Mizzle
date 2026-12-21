package app.mizzle.ui

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.graphics.Typeface
import app.mizzle.data.Appearance
import app.mizzle.data.pollenNow
import app.mizzle.data.Copy
import app.mizzle.data.HeadlineFont
import app.mizzle.data.Section
import app.mizzle.data.within
import app.mizzle.data.Day
import app.mizzle.data.Hour
import app.mizzle.data.Line
import app.mizzle.data.Moods
import app.mizzle.data.Outdoors
import app.mizzle.data.Words
import app.mizzle.data.Nowcast
import app.mizzle.data.Rain
import app.mizzle.data.RainState
import app.mizzle.data.RainSummary
import app.mizzle.data.Settings
import app.mizzle.data.Warning
import app.mizzle.data.WarningLevel
import app.mizzle.data.WeatherBundle
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JTextStyle
import java.util.Locale
import kotlinx.coroutines.launch
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

private val hhmm = DateTimeFormatter.ofPattern("HH:mm")
private val hourOnly = DateTimeFormatter.ofPattern("HH")

fun accentText(s: String, accent: Color): AnnotatedString = buildAnnotatedString {
    s.split("*").forEachIndexed { i, part ->
        if (i % 2 == 1) withStyle(SpanStyle(color = accent)) { append(part) } else append(part)
    }
}

@Composable
fun HomeScreen(
    vm: MainViewModel,
    onSettings: () -> Unit,
    onRadar: () -> Unit,
    onAskLocation: () -> Unit,
    onSearch: () -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val viewing by vm.viewing.collectAsStateWithLifecycle()
    val saved by vm.savedPlaces.collectAsStateWithLifecycle()
    val appearance by vm.appearance.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val fallback by vm.fallbackLocation.collectAsStateWithLifecycle()
    val transientError by vm.transientError.collectAsStateWithLifecycle()

    val pull by vm.pull.collectAsStateWithLifecycle()

    PullPage(
        status = pull,
        busy = pull == REFRESHING,
        onPull = { vm.pullRefresh() },
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    ) {
        when (val s = state) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            is UiState.Error -> Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).windowInsetsPadding(WindowInsets.safeDrawing).padding(28.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text("Well, *that* didn't work.".let { accentText(it, Accents.Rain) }, style = headlineStyle(40.sp))
                Spacer(Modifier.height(12.dp))
                Text(s.message, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(16.dp))
                OutlinedButton(onClick = { vm.refresh() }) { Text("Try again") }
            }
            is UiState.Ready -> Content(
                b = s.bundle,
                settings = settings,
                fallback = fallback,
                transientError = transientError,
                onToggleSweary = { vm.toggleSweary() },
                onSettings = onSettings,
                onRadar = onRadar,
                onAskLocation = onAskLocation,
                viewing = viewing,
                onSearch = onSearch,
                onBackHome = { vm.view(null) },
                saved = saved,
                onPick = { vm.view(it) },
                onToggleSave = { vm.toggleSaved(it) },
                ap = appearance,
                refreshing = refreshing,
                onLove = { key, on -> vm.setLoved(key, on) },
                onBan = { vm.setBanned(it, true) },
            )
        }
    }
}

private fun headlineStyle(size: androidx.compose.ui.unit.TextUnit, font: HeadlineFont = HeadlineFont.SANS) = TextStyle(
    fontSize = size,
    lineHeight = size * 1.04f,
    fontWeight = if (font == HeadlineFont.SERIF) FontWeight.Bold else FontWeight.Black,
    fontFamily = when (font) {
        HeadlineFont.SANS -> FontFamily.SansSerif
        HeadlineFont.SERIF -> FontFamily.Serif
        HeadlineFont.MONO -> FontFamily.Monospace
        HeadlineFont.CONDENSED -> FontFamily(Typeface.create("sans-serif-condensed", Typeface.BOLD))
    },
    letterSpacing = if (font == HeadlineFont.MONO) (-1).sp else (-0.5).sp,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Content(
    b: WeatherBundle,
    settings: Settings?,
    fallback: Boolean,
    transientError: String?,
    onToggleSweary: () -> Boolean,
    onSettings: () -> Unit,
    onRadar: () -> Unit,
    onAskLocation: () -> Unit,
    viewing: app.mizzle.data.Place?,
    onSearch: () -> Unit,
    onBackHome: () -> Unit,
    saved: List<app.mizzle.data.Place>,
    onPick: (app.mizzle.data.Place) -> Unit,
    onToggleSave: (app.mizzle.data.Place) -> Unit,
    ap: Appearance,
    refreshing: Boolean,
    onLove: (String, Boolean) -> Unit,
    onBan: (String) -> Unit,
) {
    val ctx = LocalContext.current
    val haptics = LocalHapticFeedback.current
    // Tick once a minute so rain countdowns and the headline stay current while the app is open.
    val now by produceState(System.currentTimeMillis(), b, settings?.words) {
        value = System.currentTimeMillis()
        while (true) {
            kotlinx.coroutines.delay(60_000L)
            value = System.currentTimeMillis()
        }
    }
    val zone = ZoneOffset.ofTotalSeconds(b.forecast.utcOffsetSeconds)
    val c = b.forecast.current
    val rain = Rain.summarise(b.nowcast, now)
    val mood = Moods.classify(c, rain)
    val sweary = settings?.sweary == true
    val line = Copy.pick(mood, sweary, rain?.minutes, c.tempC, c.gustMph, now, settings?.words ?: Words())
    val bg = MaterialTheme.colorScheme.background
    val fg = MaterialTheme.colorScheme.onBackground
    val accent = accentFor(mood, ap.accent, fg)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    // Easter egg: tap the weather icon 7 times quickly.
    var taps by remember { mutableIntStateOf(0) }
    var lastTap by remember { mutableLongStateOf(0L) }

    // The saying that was long-pressed; kept as it was, even if the headline moves on meanwhile.
    var picked by remember { mutableStateOf<Line?>(null) }
    val scope = rememberCoroutineScope()
    val place = viewing?.name ?: if (fallback) "London (default)" else settings?.place ?: "Here"
    val share = { l: Line ->
        val info = ShareInfo(
            l, glyphForMood(mood, c), viewing?.name ?: if (fallback) "London" else settings?.place ?: "Right here",
            "${c.tempC.roundToInt()}°, feels like ${c.feelsLikeC.roundToInt()}°, wind ${c.windMph.roundToInt()} mph",
            bg, fg, muted, accent,
        )
        scope.launch {
            if (app.mizzle.data.attempt { shareWeather(ctx, info) }.isFailure) Toast.makeText(ctx, "Couldn't make the picture.", Toast.LENGTH_SHORT).show()
        }
        Unit
    }
    picked?.let { l ->
        val key = Words.loveKey(mood, sweary, l)
        SayingSheet(
            l, accent, loved = settings?.words?.loved?.contains(key) == true,
            onLove = { onLove(key, it); picked = null },
            onBan = { onBan(it); picked = null },
            onShare = { share(l); picked = null },
            onClose = { picked = null },
        )
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            WeatherIcon(
                glyph = glyphForMood(mood, c),
                color = fg,
                background = bg,
                modifier = Modifier
                    .size(48.dp)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        val t = System.currentTimeMillis()
                        taps = if (t - lastTap < 1500) taps + 1 else 1
                        lastTap = t
                        if (taps in 4..6) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (taps >= 7) {
                            taps = 0
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            val on = onToggleSweary()
                            Toast.makeText(
                                ctx,
                                if (on) "Oh, for fuck's sake. Fine." else "Back to polite. Boring.",
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    }
                    .padding(6.dp),
            )
            Spacer(Modifier.weight(1f))
            if (viewing != null) {
                val isSaved = saved.any { it.key == viewing.key }
                IconButton(onClick = { onToggleSave(viewing) }) {
                    Icon(
                        if (isSaved) Icons.Filled.Star else Icons.Outlined.Star,
                        contentDescription = if (isSaved) "Remove bookmark" else "Bookmark this place",
                        tint = if (isSaved) Color(0xFFFFB300) else muted,
                    )
                }
                IconButton(onClick = onBackHome) {
                    Icon(Icons.Filled.Home, contentDescription = "Back to my location", tint = Accents.Rain)
                }
            }
            IconButton(onClick = { share(line) }) {
                Icon(Icons.Outlined.Share, contentDescription = "Share as a picture", tint = muted)
            }
            IconButton(onClick = onSearch) {
                Icon(Icons.Outlined.Search, contentDescription = "Search places", tint = muted)
            }
            IconButton(onClick = onSettings) {
                Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = muted)
            }
        }

        Spacer(Modifier.height(16.dp))
        val base = when (Copy.plain(line.headline).length) { in 0..28 -> 54f; in 29..46 -> 44f; else -> 38f }
        Text(
            accentText(line.headline, accent),
            style = headlineStyle((base * ap.headlineSize.scale).sp, ap.font),
            color = fg,
            modifier = Modifier.combinedClickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null,
                onLongClickLabel = "Favourite, ban or share this saying",
                onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); picked = line },
                onClick = {},
            ),
        )
        if (ap.showSubtitle) {
            Spacer(Modifier.height(14.dp))
            Text(line.sub, color = muted, fontSize = 15.sp)
        }

        Spacer(Modifier.height(28.dp))
        val aqi = b.air?.current?.let { "  ·  air ${app.mizzle.data.aqiLabel(it)}" } ?: ""
        Text(
            "$place  ·  ${c.tempC.roundToInt()}°  ·  feels ${c.feelsLikeC.roundToInt()}°  ·  wind ${c.windMph.roundToInt()} mph$aqi",
            color = fg, fontSize = 14.sp, fontWeight = FontWeight.Medium,
            modifier = Modifier.clickable(onClick = onSearch),
        )
        Outdoors.comparedWithYesterday(b.yesterday, c.tempC, now)?.let {
            Spacer(Modifier.height(4.dp))
            Text(it, color = muted, fontSize = 13.sp)
        }
        if (saved.isNotEmpty() || viewing != null) {
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = viewing == null,
                        onClick = onBackHome,
                        label = { Text("Home") },
                        leadingIcon = { Icon(Icons.Filled.Home, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    )
                }
                items(saved, key = { it.key }) { p ->
                    FilterChip(
                        selected = viewing?.key == p.key,
                        onClick = { onPick(p) },
                        label = { Text(p.name) },
                    )
                }
            }
        }
        val stale = System.currentTimeMillis() - b.fetchedAtMillis > 15 * 60_000L
        Text(
            "Updated ${Instant.ofEpochMilli(b.fetchedAtMillis).atOffset(zone).format(hhmm)}" + if (stale) " · offline, showing saved data" else if (refreshing) " · updating…" else "",
            color = if (stale) Color(0xFFFFB300) else muted, fontSize = 12.sp,
        )

        if (fallback) {
            Spacer(Modifier.height(12.dp))
            Card {
                Text("Showing London because Mizzle doesn't know where you are.", fontSize = 14.sp)
                TextButton(onClick = onAskLocation, contentPadding = PaddingValues(0.dp)) { Text("Use my location") }
            }
        }
        transientError?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = Color(0xFFE53935), fontSize = 13.sp)
        }

        ap.sections.filter { it.second }.forEach { (section, _) ->
            when (section) {
                Section.RAIN -> b.nowcast?.let { full ->
                    val nc = full.within(now, ap.rainMinutes)
                    Spacer(Modifier.height(24.dp))
                    RainCard(nc, Rain.summarise(nc, now), now, zone, ap.rainMinutes)
                }
                Section.OUTSIDE -> {
                    Spacer(Modifier.height(20.dp))
                    OutsideCard(b, now, zone, sweary)
                }
                Section.WARNINGS -> if (b.warnings.isNotEmpty()) {
                    Spacer(Modifier.height(20.dp))
                    SectionTitle("Met Office warnings")
                    b.warnings.forEach { WarningRow(it) }
                }
                Section.HOURLY -> {
                    Spacer(Modifier.height(24.dp))
                    SectionTitle("Next ${ap.hours} hours")
                    HourlyRow(b.forecast.hours.filter { it.timeMillis >= now - 3_600_000L }.take(ap.hours), zone, bg)
                }
                Section.DAILY -> {
                    Spacer(Modifier.height(24.dp))
                    SectionTitle("Next 7 days")
                    b.forecast.days.take(8).forEachIndexed { i, d -> DayRow(d, i, zone, bg) }
                }
                Section.DETAILS -> {
                    Spacer(Modifier.height(24.dp))
                    SectionTitle("Details")
                    DetailsGrid(b, zone)
                }
                Section.RADAR -> {
                    Spacer(Modifier.height(20.dp))
                    OutlinedButton(onClick = onRadar, modifier = Modifier.fillMaxWidth()) { Text("Rain radar") }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        Text(
            "Forecast: Open-Meteo.com (CC BY 4.0), using Met Office UKV and other models. " +
                "Rain: ${b.nowcast?.source ?: "unavailable"}. Warnings: Met Office.",
            color = muted, fontSize = 11.sp,
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun OutsideCard(b: WeatherBundle, now: Long, zone: ZoneOffset, sweary: Boolean) {
    val time = { t: Long -> Instant.ofEpochMilli(t).atOffset(zone).format(hhmm) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val rows = remember(b, now, sweary) {
        listOfNotNull(
            "Washing line" to Outdoors.washingText(Outdoors.washing(b.forecast, b.nowcast, now), sweary, now, time),
            Outdoors.bestOuting(b.forecast, b.nowcast, now)?.let { "Best time to go out" to Outdoors.outingText(it, sweary, time) },
        )
    }
    Card {
        rows.forEachIndexed { i, (title, text) ->
            if (i > 0) Spacer(Modifier.height(14.dp))
            Text(title, fontSize = 12.sp, color = muted)
            Text(text.first, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(text.second, fontSize = 13.sp, color = muted)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SayingSheet(
    line: Line, accent: Color, loved: Boolean,
    onLove: (Boolean) -> Unit, onBan: (String) -> Unit, onShare: () -> Unit, onClose: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onClose, containerColor = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp)) {
            Text(accentText(line.headline, accent), fontSize = 24.sp, lineHeight = 27.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(12.dp))
            val row = @Composable { label: String, onClick: () -> Unit ->
                Text(label, Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp), fontSize = 16.sp)
            }
            row(if (loved) "Remove from favourites" else "Favourite: show it more often") { onLove(!loved) }
            // A scrambled saying can lose just the piece that grates.
            line.parts.forEach { p -> row("Never show “${templateText(p)}”") { onBan(p) } }
            row("Share as a picture", onShare)
        }
    }
}

/** An unfilled saying for display in lists: "Rain in … minutes". */
fun templateText(s: String): String = Copy.plain(s).replace(Regex("""\{\w+\}"""), "…")

@Composable
private fun Card(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(16.dp),
    ) { content() }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text.uppercase(),
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.2.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

private fun rainSentence(r: RainSummary?, now: Long, zone: ZoneOffset): String {
    if (r == null) return "No short-range rain data right now."
    val what = if (r.snow) "snow" else "rain"
    val at = { m: Int -> Instant.ofEpochMilli(now + m * 60_000L).atOffset(zone).format(hhmm) }
    val about = if (r.approximate) "about " else ""
    val strength = when { r.heavy -> "Heavy "; r.light -> "Light "; else -> "" }
    return when (r.state) {
        RainState.DRY -> "Dry for the next ${formatSpan(r.horizonMinutes)}."
        RainState.STARTING -> {
            val m = r.minutes ?: 0
            if (m <= 2) "${(strength + what).replaceFirstChar { it.uppercase() }} any minute now."
            else "${(strength + what).replaceFirstChar { it.uppercase() }} starting in ${about}$m min (${at(m)})."
        }
        RainState.STOPPING -> {
            val m = r.minutes ?: 0
            "${(strength + what).replaceFirstChar { it.uppercase() }} stopping in ${about}$m min (${at(m)})."
        }
        RainState.RAINING -> "${(strength + what).replaceFirstChar { it.uppercase() }} for at least the next ${formatSpan(r.horizonMinutes)}."
    }
}

private fun formatSpan(minutes: Int): String = when {
    minutes >= 90 -> "${(minutes / 60.0).roundToInt()} hours"
    minutes >= 55 -> "hour"
    else -> "$minutes minutes"
}

@Composable
private fun RainCard(nc: Nowcast, r: RainSummary?, now: Long, zone: ZoneOffset, rangeMinutes: Int) {
    val pts = nc.points
    val rangeMs = rangeMinutes * 60_000f
    Card {
        Text(rainSentence(r, now, zone), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        val anyRain = pts.any { it.mmPerHour >= Rain.WET }
        if (anyRain) {
            Spacer(Modifier.height(12.dp))
            val barColor = if (r?.snow == true) Color(0xFF00B8D9) else Accents.Rain
            val track = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
            Canvas(Modifier.fillMaxWidth().height(72.dp)) {
                pts.forEach { p ->
                    if (p.mmPerHour < Rain.WET) return@forEach
                    val x0 = ((maxOf(p.startMillis, now) - now) / rangeMs * size.width).coerceIn(0f, size.width)
                    val x1 = ((p.endMillis - now) / rangeMs * size.width).coerceIn(0f, size.width)
                    val gap = minOf((x1 - x0) * 0.2f, 3f)
                    // sqrt scale so drizzle is visible but downpours still stand out; 8 mm/h fills the chart.
                    val frac = sqrt(min(p.mmPerHour, 8.0) / 8.0).toFloat()
                    val h = maxOf(size.height * frac, 4f)
                    drawRoundRect(
                        barColor,
                        topLeft = Offset(x0 + gap / 2, size.height - h),
                        size = Size(maxOf(x1 - x0 - gap, 1f), h),
                        cornerRadius = CornerRadius(3f, 3f),
                    )
                }
                drawLine(track, Offset(0f, size.height), Offset(size.width, size.height), 2f)
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val labels = when (rangeMinutes) {
                    60 -> listOf("Now", "+15", "+30", "+45", "+1h")
                    120 -> listOf("Now", "+30", "+1h", "+90", "+2h")
                    else -> (0..(rangeMinutes / 60)).map { if (it == 0) "Now" else "+${it}h" }
                }
                labels.forEach { Text(it, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        Spacer(Modifier.height(6.dp))
        val detail = when {
            nc.source.contains("then") -> "minute by minute for the first hour, then 15-minute steps"
            nc.resolutionMinutes == 1 -> "minute by minute"
            else -> "${nc.resolutionMinutes}-minute steps"
        }
        Text("${nc.source} · $detail", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DetailsGrid(b: WeatherBundle, zone: ZoneOffset) {
    val c = b.forecast.current
    val today = b.forecast.days.firstOrNull()
    val t = { ms: Long? -> ms?.let { Instant.ofEpochMilli(it).atOffset(zone).format(hhmm) } ?: "–" }
    val items = buildList {
        add("Feels like" to "${c.feelsLikeC.roundToInt()}°")
        add("Humidity" to "${c.humidity}%")
        add("Wind" to "${c.windMph.roundToInt()} mph, gusts ${c.gustMph.roundToInt()}")
        add("UV index" to (c.uv?.let { "${it.roundToInt()} now" } ?: "–") + (today?.uvMax?.let { ", ${it.roundToInt()} max" } ?: ""))
        b.air?.current?.let { add("Air quality" to "$it, ${app.mizzle.data.aqiLabel(it)}") }
        b.air?.pollenNow(System.currentTimeMillis())?.let { add("Pollen" to "${it.label}${if (it.level > 0) " (${it.type})" else ""}") }
        c.pressureHpa?.let { add("Pressure" to "${it.roundToInt()} hPa") }
        c.visibilityM?.let { add("Visibility" to if (it >= 10_000) "10+ km" else "${(it / 1000.0 * 10).roundToInt() / 10.0} km") }
        c.cloudCover?.let { add("Cloud cover" to "$it%") }
        today?.let { add("Rain today" to "${(it.precipMm * 10).roundToInt() / 10.0} mm") }
        add("Sunrise" to t(today?.sunriseMillis))
        add("Sunset" to t(today?.sunsetMillis))
    }
    Card {
        items.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                row.forEach { (k, v) ->
                    Column(Modifier.weight(1f)) {
                        Text(k, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(v, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun WarningRow(w: Warning) {
    val color = when (w.level) {
        WarningLevel.RED -> Color(0xFFE53935)
        WarningLevel.AMBER -> Color(0xFFFFA000)
        WarningLevel.YELLOW -> Color(0xFFFDD835)
    }
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Box(Modifier.width(5.dp).height(44.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Spacer(Modifier.width(10.dp))
        Column {
            Text(w.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            if (w.description.isNotBlank()) {
                Text(w.description, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3)
            }
        }
    }
}

@Composable
private fun HourlyRow(hours: List<Hour>, zone: ZoneOffset, bg: Color) {
    val fg = MaterialTheme.colorScheme.onBackground
    LazyRow(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        items(hours) { h ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(Instant.ofEpochMilli(h.timeMillis).atOffset(zone).format(hourOnly), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                WeatherIcon(glyphFor(h.code, h.isDay), fg, bg, Modifier.size(30.dp))
                Spacer(Modifier.height(4.dp))
                Text("${h.tempC.roundToInt()}°", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                val pp = h.precipProbability
                Text(if (pp != null && pp >= 10) "$pp%" else " ", fontSize = 11.sp, color = Accents.Rain)
            }
        }
    }
}

@Composable
private fun DayRow(d: Day, index: Int, zone: ZoneOffset, bg: Color) {
    val fg = MaterialTheme.colorScheme.onBackground
    val date = Instant.ofEpochMilli(d.dateMillis).atOffset(zone).toLocalDate()
    val name = when (index) {
        0 -> "Today"
        1 -> "Tomorrow"
        else -> date.dayOfWeek.getDisplayName(JTextStyle.FULL, Locale.UK)
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.weight(1f), fontSize = 15.sp)
        val pp = d.precipProbability
        Text(if (pp != null && pp >= 10) "$pp%" else "", Modifier.width(44.dp), fontSize = 12.sp, color = Accents.Rain)
        WeatherIcon(glyphFor(d.code, true), fg, bg, Modifier.size(28.dp))
        Spacer(Modifier.width(16.dp))
        Text("${d.minC.roundToInt()}°", Modifier.width(36.dp), fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("${d.maxC.roundToInt()}°", Modifier.width(36.dp), fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}
