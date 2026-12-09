package app.mizzle.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import app.mizzle.data.Appearance
import app.mizzle.data.Place
import app.mizzle.data.WeatherRepository
import app.mizzle.data.appearanceFlow
import app.mizzle.data.savedPlacesFlow
import app.mizzle.data.settings
import app.mizzle.ui.MizzleTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Settings for one home-screen widget. Opens when adding a widget, or via long-press → settings on Android 12+. */
class WidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        setResult(Activity.RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }
        enableEdgeToEdge()

        lifecycleScope.launch {
            val initial = widgetConfig(id)
            setContent {
                val ap by appearanceFlow().collectAsState(initial = Appearance())
                val saved by savedPlacesFlow().collectAsState(initial = emptyList())
                MizzleTheme(ap) {
                    ConfigScreen(initial, saved, onCancel = { finish() }) { cfg -> save(id, cfg) }
                }
            }
        }
    }

    private fun save(id: Int, cfg: WidgetConfig) {
        lifecycleScope.launch {
            saveWidgetConfig(id, cfg)
            // Make sure there's data to show straight away for a saved place.
            cfg.place?.let { p ->
                if (widgetData(p.key) == null) {
                    runCatching { WeatherRepository.load(p.lat, p.lon, settings().tomorrowKey) }.getOrNull()?.let {
                        saveWidgetData(p.key, WidgetData.from(it, p.name))
                    }
                }
            }
            WidgetRefresher.redraw(this@WidgetConfigActivity)
            if (cfg.place == null && widgetData(WidgetConfig.HOME) == null) WidgetRefresher.refreshNow(this@WidgetConfigActivity)
            setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
            finish()
        }
    }
}

@Composable
private fun ConfigScreen(initial: WidgetConfig, saved: List<Place>, onCancel: () -> Unit, onSave: (WidgetConfig) -> Unit) {
    var c by remember { mutableStateOf(initial) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Text("Widget settings", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(
            "Resize the widget on your home screen and it adapts: small shows the essentials, bigger adds rain bars, hourly and daily forecasts.",
            fontSize = 13.sp, color = muted, modifier = Modifier.padding(top = 4.dp),
        )

        Group("Location") {
            Chips(listOf<Place?>(null) + saved, c.place, { it?.name ?: "My location" }) { c = c.copy(place = it) }
            if (saved.isEmpty()) {
                Text("Bookmark places in the app (the star) to use them here.", fontSize = 12.sp, color = muted, modifier = Modifier.padding(top = 4.dp))
            }
        }
        Group("When tapped") {
            Chips(TapAction.values().toList(), c.tap, { it.label }) { c = c.copy(tap = it) }
        }
        Group("Look") {
            Chips(WidgetTheme.values().toList(), c.theme, { it.label }) { c = c.copy(theme = it) }
            if (c.theme != WidgetTheme.CLEAR) {
                Spacer(Modifier.height(10.dp))
                Text("Background opacity: ${c.opacity}%", fontSize = 14.sp)
                Slider(
                    value = c.opacity.toFloat(),
                    onValueChange = { c = c.copy(opacity = ((it / 5f).roundToInt() * 5)) },
                    valueRange = 0f..100f, steps = 19,
                )
            }
            Text("Text size", fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))
            Chips(WidgetText.values().toList(), c.text, { it.label }) { c = c.copy(text = it) }
        }
        Group("Show") {
            Toggle("Temperature and place", c.showTempPlace) { c = c.copy(showTempPlace = it) }
            Toggle("Headline", c.showHeadline) { c = c.copy(showHeadline = it) }
            Toggle("Line under the headline", c.showSubtitle) { c = c.copy(showSubtitle = it) }
            Toggle("Rain timing (\"Rain from 15:15\")", c.showRainSentence) { c = c.copy(showRainSentence = it) }
            Toggle("Rain bars", c.showRainBars) { c = c.copy(showRainBars = it) }
            Toggle("Hourly forecast", c.showHourly) { c = c.copy(showHourly = it) }
            Toggle("Daily forecast", c.showDaily) { c = c.copy(showDaily = it) }
            Toggle("Last updated time", c.showUpdated) { c = c.copy(showUpdated = it) }
            Text("Things only appear when the widget is big enough for them.", fontSize = 12.sp, color = muted, modifier = Modifier.padding(top = 4.dp))
        }
        Group("Rain bars cover") {
            Chips(listOf(60, 120, 180, 360), c.rainMinutes, { if (it == 60) "1 hour" else "${it / 60} hours" }) { c = c.copy(rainMinutes = it) }
        }

        Spacer(Modifier.height(20.dp))
        Row {
            Button(onClick = { onSave(c) }) { Text("Save") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = onCancel) { Text("Cancel") }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Spacer(Modifier.height(18.dp))
    Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
    content()
    Spacer(Modifier.height(14.dp))
    HorizontalDivider()
}

@Composable
private fun <T> Chips(options: List<T>, selected: T, label: (T) -> String, onPick: (T) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o -> FilterChip(selected = o == selected, onClick = { onPick(o) }, label = { Text(label(o)) }) }
    }
}

@Composable
private fun Toggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontSize = 15.sp)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
