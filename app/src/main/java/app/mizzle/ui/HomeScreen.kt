package app.mizzle.ui

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mizzle.data.Copy
import app.mizzle.data.Day
import app.mizzle.data.Hour
import app.mizzle.data.Moods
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
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

private val hhmm = DateTimeFormatter.ofPattern("HH:mm")

fun accentText(s: String, accent: Color): AnnotatedString = buildAnnotatedString {
    s.split("*").forEachIndexed { i, part ->
        if (i % 2 == 1) withStyle(SpanStyle(color = accent)) { append(part) } else append(part)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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
    val settings by vm.settings.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val fallback by vm.fallbackLocation.collectAsStateWithLifecycle()
    val transientError by vm.transientError.collectAsStateWithLifecycle()

    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = { vm.refresh() },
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
            )
        }
    }
}

private fun headlineStyle(size: androidx.compose.ui.unit.TextUnit) = TextStyle(
    fontSize = size,
    lineHeight = size * 1.02f,
    fontWeight = FontWeight.Black,
    letterSpacing = (-0.5).sp,
)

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
) {
    val ctx = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val now = System.currentTimeMillis()
    val zone = ZoneOffset.ofTotalSeconds(b.forecast.utcOffsetSeconds)
    val c = b.forecast.current
    val rain = Rain.summarise(b.nowcast, now)
    val mood = Moods.classify(c, rain)
    val sweary = settings?.sweary == true
    val line = Copy.pick(mood, sweary, rain?.minutes, c.tempC, c.gustMph, now)
    val accent = Accents.forMood(mood)
    val bg = MaterialTheme.colorScheme.background
    val fg = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    // Easter egg: tap the weather icon 7 times quickly.
    var taps by remember { mutableIntStateOf(0) }
    var lastTap by remember { mutableLongStateOf(0L) }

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
                    .size(72.dp)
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
                    },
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
            IconButton(onClick = onSearch) {
                Icon(Icons.Outlined.Search, contentDescription = "Search places", tint = muted)
            }
            IconButton(onClick = onSettings) {
                Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = muted)
            }
        }

        Spacer(Modifier.height(56.dp))
        val size = if (Copy.plain(line.headline).length > 28) 44.sp else 54.sp
        Text(accentText(line.headline, accent), style = headlineStyle(size), color = fg)
        Spacer(Modifier.height(14.dp))
        Text(line.sub, color = muted, fontSize = 15.sp)

        Spacer(Modifier.height(28.dp))
        val place = viewing?.name ?: if (fallback) "London (default)" else settings?.place ?: "Here"
        val aqi = b.air?.current?.let { "  ·  air ${app.mizzle.data.aqiLabel(it)}" } ?: ""
        Text(
            "$place  ·  ${c.tempC.roundToInt()}°  ·  feels ${c.feelsLikeC.roundToInt()}°  ·  wind ${c.windMph.roundToInt()} mph$aqi",
            color = fg, fontSize = 14.sp, fontWeight = FontWeight.Medium,
            modifier = Modifier.clickable(onClick = onSearch),
        )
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
        Text(
            "Updated ${Instant.ofEpochMilli(b.fetchedAtMillis).atOffset(zone).format(hhmm)}",
            color = muted, fontSize = 12.sp,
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

        b.nowcast?.let { nc ->
            Spacer(Modifier.height(24.dp))
            RainCard(nc, rain, now, zone)
        }

        if (b.warnings.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            SectionTitle("Met Office warnings")
            b.warnings.forEach { WarningRow(it) }
        }

        Spacer(Modifier.height(24.dp))
        SectionTitle("Next 24 hours")
        HourlyRow(b.forecast.hours.filter { it.timeMillis >= now - 3_600_000L }.take(24), zone, bg)

        Spacer(Modifier.height(24.dp))
        SectionTitle("Next 7 days")
        b.forecast.days.take(8).forEachIndexed { i, d -> DayRow(d, i, zone, bg) }

        Spacer(Modifier.height(20.dp))
        OutlinedButton(onClick = onRadar, modifier = Modifier.fillMaxWidth()) { Text("Rain radar") }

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
private fun RainCard(nc: Nowcast, r: RainSummary?, now: Long, zone: ZoneOffset) {
    val pts = nc.points.filter { it.endMillis > now }
    Card {
        Text(rainSentence(r, now, zone), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        val anyRain = pts.any { it.mmPerHour >= Rain.WET }
        if (anyRain) {
            Spacer(Modifier.height(12.dp))
            val barColor = if (r?.snow == true) Color(0xFF00B8D9) else Accents.Rain
            val track = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
            Canvas(Modifier.fillMaxWidth().height(72.dp)) {
                val n = pts.size
                val slot = size.width / n
                val gap = if (n > 30) slot * 0.15f else slot * 0.2f
                pts.forEachIndexed { i, p ->
                    // sqrt scale so drizzle is visible but downpours still stand out; 8 mm/h fills the chart.
                    val frac = sqrt(min(p.mmPerHour, 8.0) / 8.0).toFloat()
                    val h = if (p.mmPerHour < Rain.WET) 0f else maxOf(size.height * frac, 4f)
                    drawRoundRect(
                        barColor,
                        topLeft = Offset(i * slot + gap / 2, size.height - h),
                        size = Size(slot - gap, h),
                        cornerRadius = CornerRadius(3f, 3f),
                    )
                }
                drawLine(track, Offset(0f, size.height), Offset(size.width, size.height), 2f)
            }
            Spacer(Modifier.height(6.dp))
            val spanMin = pts.lastOrNull()?.let { ((it.endMillis - now) / 60_000).toInt() } ?: 60
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val labels = if (spanMin <= 75) listOf("Now", "+15", "+30", "+45", "+60")
                else (0..((spanMin + 10) / 60)).map { if (it == 0) "Now" else "+${it}h" }
                labels.forEach { Text(it, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "${nc.source} · ${if (nc.resolutionMinutes == 1) "minute by minute" else "${nc.resolutionMinutes}-minute steps"}",
            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
                Text(Instant.ofEpochMilli(h.timeMillis).atOffset(zone).format(DateTimeFormatter.ofPattern("HH")), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
