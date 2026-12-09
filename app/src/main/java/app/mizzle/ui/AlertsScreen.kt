package app.mizzle.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mizzle.data.CustomRule
import app.mizzle.data.Metric
import app.mizzle.data.RuleKind
import app.mizzle.data.RuleSetting
import app.mizzle.data.Scope
import app.mizzle.data.ALL_DAYS
import app.mizzle.data.dayName
import app.mizzle.data.dayOn
import app.mizzle.data.daysLabel
import app.mizzle.data.formatNumber
import app.mizzle.data.formatTime
import kotlin.math.roundToInt

private fun kindColor(k: RuleKind): Color = when (k) {
    RuleKind.DAILY -> Color(0xFFFFB300)
    RuleKind.SEVERE -> Color(0xFFE53935)
    RuleKind.PRECIP, RuleKind.RAIN_STOP, RuleKind.UMBRELLA -> Color(0xFF1E88FF)
    RuleKind.THUNDER -> Color(0xFF8E44FF)
    RuleKind.FROST, RuleKind.FREEZING_DAY, RuleKind.SNOW_DAY -> Color(0xFF00B8D9)
    RuleKind.WIND, RuleKind.AIR -> Color(0xFF14B88A)
    RuleKind.HOT_DAY, RuleKind.HEATWAVE -> Color(0xFFFF2D55)
    RuleKind.SUNSCREEN -> Color(0xFFFF6B00)
    RuleKind.POLLEN -> Color(0xFFC0CA33)
}

private fun summary(k: RuleKind, r: RuleSetting): String {
    val parts = mutableListOf<String>()
    r.time?.let { parts += formatTime(it) } ?: parts.add("Whenever it happens")
    val t = k.threshold
    if (t != null && r.threshold != null) parts += "${t.label.let { l -> if (l.length > 1 && l[1].isUpperCase()) l else l.replaceFirstChar { c -> c.lowercase() } }} ${formatNumber(r.threshold)}${if (t.unit.isEmpty()) "" else if (t.unit.startsWith("°") || t.unit == "%") t.unit else " " + t.unit}"
    if (k != RuleKind.SEVERE) daysLabel(r.days)?.let { parts += it }
    return parts.joinToString(" · ")
}

private fun customSummary(c: CustomRule): String {
    val unit = c.metric.unit.let { if (it.isEmpty()) "" else if (it.startsWith("°") || it == "%") it else " $it" }
    val whenText = when (c.scope) {
        Scope.NEXT_12H -> "any time"
        Scope.TODAY -> "today, checked at ${formatTime(c.time)}"
        Scope.TOMORROW -> "tomorrow, checked at ${formatTime(c.time)}"
    }
    return "${c.metric.label} ${if (c.above) "above" else "below"} ${formatNumber(c.value)}$unit, $whenText" + (daysLabel(c.days)?.let { " · $it" } ?: "")
}

@Composable
fun AlertsScreen(vm: MainViewModel, onBack: () -> Unit) {
    val cfg by vm.alertConfig.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val config = cfg ?: return
    var editing by remember { mutableStateOf<RuleKind?>(null) }
    var editingCustom by remember { mutableStateOf<CustomRule?>(null) }
    var creating by remember { mutableStateOf(false) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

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
            Text("Alerts", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        if (settings?.alerts == false) {
            Text("All alerts are switched off in Settings.", color = Color(0xFFE53935), fontSize = 13.sp, modifier = Modifier.padding(8.dp))
        }
        Text(
            "For your current location. Checked about every 15 minutes, so timed alerts can arrive up to 15 minutes late.",
            color = muted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
        Spacer(Modifier.height(8.dp))

        RuleKind.values().forEach { k ->
            val r = config.of(k)
            RuleRow(
                color = kindColor(k),
                title = k.title,
                description = k.description,
                detail = if (k.defaultTime != null || k.threshold != null || (k != RuleKind.SEVERE && r.days != ALL_DAYS)) summary(k, r) else null,
                enabled = r.enabled,
                onToggle = { vm.saveRule(k, r.copy(enabled = it)) },
                onDetail = { editing = k },
            )
        }

        Spacer(Modifier.height(20.dp))
        Text("YOUR OWN ALERTS", fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, color = muted, modifier = Modifier.padding(horizontal = 8.dp))
        Spacer(Modifier.height(4.dp))
        config.custom.forEach { c ->
            RuleRow(
                color = Accents.Rain,
                title = c.name,
                description = null,
                detail = customSummary(c),
                enabled = c.enabled,
                onToggle = { vm.saveCustom(c.copy(enabled = it)) },
                onDetail = { editingCustom = c },
            )
        }
        Row(
            Modifier.fillMaxWidth().clickable { creating = true }.padding(horizontal = 8.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = Accents.Rain)
            Spacer(Modifier.width(16.dp))
            Text("Create custom alert", fontSize = 17.sp)
        }
        Spacer(Modifier.height(32.dp))
    }

    editing?.let { k ->
        RuleDialog(k, config.of(k), onDismiss = { editing = null }) { vm.saveRule(k, it); editing = null }
    }
    if (creating || editingCustom != null) {
        CustomRuleDialog(
            initial = editingCustom,
            onDismiss = { creating = false; editingCustom = null },
            onDelete = editingCustom?.let { c -> { vm.deleteCustom(c); editingCustom = null } },
            onSave = { vm.saveCustom(it); creating = false; editingCustom = null },
        )
    }
}

@Composable
private fun RuleRow(
    color: Color,
    title: String,
    description: String?,
    detail: String?,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    onDetail: () -> Unit,
) {
    Column {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onDetail).padding(horizontal = 8.dp, vertical = 14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(Modifier.padding(top = 6.dp).size(12.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 17.sp)
                description?.let { Text(it, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                detail?.let {
                    Spacer(Modifier.height(6.dp))
                    Text("$it  ›", fontSize = 14.sp, color = Accents.Rain)
                }
            }
            Spacer(Modifier.width(8.dp))
            Switch(checked = enabled, onCheckedChange = onToggle)
        }
        HorizontalDivider()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(initial: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val state = rememberTimePickerState(initialHour = initial / 60, initialMinute = initial % 60, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = { onPick(state.hour * 60 + state.minute) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        text = { TimePicker(state = state) },
    )
}

@Composable
private fun ThresholdSlider(label: String, unit: String, value: Float, min: Float, max: Float, step: Float, onChange: (Float) -> Unit) {
    val suffix = if (unit.isEmpty()) "" else if (unit.startsWith("°") || unit == "%") unit else " $unit"
    Text("$label: ${formatNumber(value.toDouble())}$suffix", fontSize = 15.sp, fontWeight = FontWeight.Medium)
    val steps = (((max - min) / step).roundToInt() - 1).coerceAtLeast(0)
    Slider(value = value, onValueChange = { onChange((Math.round((it - min) / step) * step + min)) }, valueRange = min..max, steps = steps)
}

@Composable
private fun DayPicker(mask: Int, onChange: (Int) -> Unit) {
    Text("Days", fontSize = 15.sp, fontWeight = FontWeight.Medium)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (i in 0..6) {
            FilterChip(
                selected = dayOn(mask, i + 1),
                onClick = { onChange(mask xor (1 shl i)) },
                label = { Text(dayName(i)) },
            )
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton(onClick = { onChange(ALL_DAYS) }) { Text("Every day") }
        TextButton(onClick = { onChange(31) }) { Text("Weekdays") }
        TextButton(onClick = { onChange(96) }) { Text("Weekends") }
    }
}

@Composable
private fun RuleDialog(k: RuleKind, r: RuleSetting, onDismiss: () -> Unit, onSave: (RuleSetting) -> Unit) {
    var time by remember { mutableIntStateOf(r.time ?: 0) }
    var threshold by remember { mutableFloatStateOf((r.threshold ?: k.threshold?.default ?: 0.0).toFloat()) }
    var days by remember { mutableIntStateOf(r.days) }
    var pickingTime by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(k.title) },
        text = {
            Column {
                Text(k.description, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (r.time != null) {
                    Spacer(Modifier.height(16.dp))
                    OutlinedButton(onClick = { pickingTime = true }) { Text("Check at ${formatTime(time)}") }
                }
                k.threshold?.let { t ->
                    Spacer(Modifier.height(16.dp))
                    ThresholdSlider(t.label, t.unit, threshold, t.min.toFloat(), t.max.toFloat(), t.step.toFloat()) { threshold = it }
                }
                if (k != RuleKind.SEVERE) {
                    Spacer(Modifier.height(12.dp))
                    DayPicker(days) { days = it }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(r.copy(time = if (r.time != null) time else null, threshold = k.threshold?.let { threshold.toDouble() }, days = days))
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
    if (pickingTime) TimeDialog(time, onDismiss = { pickingTime = false }) { time = it; pickingTime = false }
}

@Composable
private fun CustomRuleDialog(
    initial: CustomRule?,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)?,
    onSave: (CustomRule) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var metric by remember { mutableStateOf(initial?.metric ?: Metric.TEMP) }
    var above by remember { mutableStateOf(initial?.above ?: true) }
    var valueText by remember { mutableStateOf(initial?.value?.let { formatNumber(it) } ?: "") }
    var scope by remember { mutableStateOf(initial?.scope ?: Scope.TODAY) }
    var time by remember { mutableIntStateOf(initial?.time ?: (7 * 60 + 30)) }
    var days by remember { mutableIntStateOf(initial?.days ?: ALL_DAYS) }
    var metricMenu by remember { mutableStateOf(false) }
    var pickingTime by remember { mutableStateOf(false) }
    val value = valueText.replace(',', '.').toDoubleOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New alert" else "Edit alert") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it }, singleLine = true,
                    label = { Text("Name, e.g. \"Too hot to cycle\"") }, modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                Box {
                    OutlinedButton(onClick = { metricMenu = true }) { Text("When: ${metric.label} ▾") }
                    DropdownMenu(expanded = metricMenu, onDismissRequest = { metricMenu = false }) {
                        Metric.values().forEach { m ->
                            DropdownMenuItem(text = { Text(m.label) }, onClick = { metric = m; metricMenu = false })
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(selected = above, onClick = { above = true }, label = { Text("goes above") })
                    FilterChip(selected = !above, onClick = { above = false }, label = { Text("drops below") })
                }
                OutlinedTextField(
                    value = valueText, onValueChange = { valueText = it }, singleLine = true,
                    label = { Text("Value${if (metric.unit.isEmpty()) "" else " (${metric.unit})"}") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = valueText.isNotEmpty() && value == null,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Scope.values().forEach { sc ->
                        FilterChip(
                            selected = scope == sc, onClick = { scope = sc },
                            label = { Text(when (sc) { Scope.NEXT_12H -> "Any time"; Scope.TODAY -> "Today"; Scope.TOMORROW -> "Tomorrow" }) },
                        )
                    }
                }
                Text(scope.label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (scope != Scope.NEXT_12H) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { pickingTime = true }) { Text("Check at ${formatTime(time)}") }
                }
                Spacer(Modifier.height(8.dp))
                DayPicker(days) { days = it }
                if (onDelete != null) {
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = onDelete) { Text("Delete this alert", color = Color(0xFFE53935)) }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = value != null,
                onClick = {
                    val v = value ?: return@TextButton
                    val n = name.trim().ifBlank { "${metric.label} ${if (above) "above" else "below"} ${formatNumber(v)}" }
                    val base = initial ?: CustomRule(name = n, metric = metric, above = above, value = v, scope = scope, time = time)
                    onSave(base.copy(name = n, metric = metric, above = above, value = v, scope = scope, time = time, days = days))
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
    if (pickingTime) TimeDialog(time, onDismiss = { pickingTime = false }) { time = it; pickingTime = false }
}
