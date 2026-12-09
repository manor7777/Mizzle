package app.mizzle.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mizzle.data.AccentChoice
import app.mizzle.data.Appearance
import app.mizzle.data.HeadlineFont
import app.mizzle.data.HeadlineSize
import app.mizzle.data.ThemeMode

@Composable
fun AppearanceScreen(vm: MainViewModel, onBack: () -> Unit) {
    val ap by vm.appearance.collectAsStateWithLifecycle()
    val a = ap
    fun set(n: Appearance) = vm.saveAppearance(n)

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Text("Appearance", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }

        Group("Theme") {
            Chips(ThemeMode.values().toList(), a.theme, { it.label }) { set(a.copy(theme = it)) }
        }

        Group("Accent colour") {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AccentChoice.values().forEach { c ->
                    val selected = a.accent == c
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { set(a.copy(accent = c)) }) {
                        val swatch = when (c) {
                            AccentChoice.WEATHER -> Color(0xFF1E88FF)
                            AccentChoice.MONO -> MaterialTheme.colorScheme.onBackground
                            else -> Color(c.argb!!)
                        }
                        Box(
                            Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(if (selected) 3.dp else 0.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = if (selected) 1f else 0f), CircleShape),
                        ) {
                            if (c == AccentChoice.WEATHER) {
                                // Split swatch hints at "changes with the weather".
                                Box(Modifier.size(18.dp, 36.dp).background(Color(0xFFFF2D55)))
                            }
                        }
                        Text(c.label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Text(
                "\"Weather\" changes colour with the conditions: blue for rain, pink for heat and so on.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp),
            )
        }

        Group("Headline") {
            Text("Size", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Chips(HeadlineSize.values().toList(), a.headlineSize, { it.label }) { set(a.copy(headlineSize = it)) }
            Spacer(Modifier.height(8.dp))
            Text("Font", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Chips(HeadlineFont.values().toList(), a.font, { it.label }) { set(a.copy(font = it)) }
            Toggle("Show the line under the headline", a.showSubtitle) { set(a.copy(showSubtitle = it)) }
            Toggle("Compact top (less space above the headline)", a.compactHeader) { set(a.copy(compactHeader = it)) }
        }

        Group("Rain chart") {
            Chips(listOf(60, 120, 180, 360), a.rainMinutes, { if (it == 60) "1 hour" else "${it / 60} hours" }) { set(a.copy(rainMinutes = it)) }
            Text(
                "With a Tomorrow.io key the first hour is minute by minute; beyond that it's the Met Office's 15-minute steps.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp),
            )
        }

        Group("Hourly forecast") {
            Chips(listOf(12, 24, 48), a.hours, { "$it hours" }) { set(a.copy(hours = it)) }
        }

        Group("Layout") {
            Text(
                "Reorder with the arrows, hide with the switch.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp),
            )
            a.sections.forEachIndexed { i, (section, shown) ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(section.label, Modifier.weight(1f), fontSize = 15.sp, color = if (shown) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant)
                    IconButton(onClick = { set(a.copy(sections = a.sections.swap(i, i - 1))) }, enabled = i > 0) {
                        Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Move up")
                    }
                    IconButton(onClick = { set(a.copy(sections = a.sections.swap(i, i + 1))) }, enabled = i < a.sections.lastIndex) {
                        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Move down")
                    }
                    Switch(checked = shown, onCheckedChange = { on ->
                        set(a.copy(sections = a.sections.mapIndexed { j, p -> if (j == i) p.first to on else p }))
                    })
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        OutlinedButton(onClick = { set(Appearance()) }) { Text("Reset to default") }
        Spacer(Modifier.height(32.dp))
    }
}

private fun <T> List<T>.swap(i: Int, j: Int): List<T> {
    if (j !in indices) return this
    val m = toMutableList()
    val t = m[i]; m[i] = m[j]; m[j] = t
    return m
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Spacer(Modifier.height(18.dp))
    Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
    content()
    Spacer(Modifier.height(18.dp))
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
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontSize = 15.sp)
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
