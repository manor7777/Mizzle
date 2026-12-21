package app.mizzle.ui

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.compose.runtime.rememberCoroutineScope
import app.mizzle.data.Backup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mizzle.data.Copy
import app.mizzle.work.Notifier

@Composable
fun SettingsScreen(vm: MainViewModel, onBack: () -> Unit, onAlerts: () -> Unit, onAppearance: () -> Unit) {
    val ctx = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val s = settings ?: return
    var key by rememberSaveable(s.tomorrowKey) { mutableStateOf(s.tomorrowKey) }
    var canNotify by remember { mutableStateOf(Notifier.canNotify(ctx)) }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        canNotify = Notifier.canNotify(ctx)
    }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val scope = rememberCoroutineScope()
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val ok = runCatching {
                val text = Backup.export(ctx)
                withContext(Dispatchers.IO) { ctx.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) } }
            }.isSuccess
            Toast.makeText(ctx, if (ok) "Settings saved." else "Couldn't save the file.", Toast.LENGTH_SHORT).show()
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val result = runCatching {
                val text = withContext(Dispatchers.IO) { ctx.contentResolver.openInputStream(uri)?.use { readCapped(it) } }
                Backup.import(ctx, text ?: error("Empty file"))
            }
            Toast.makeText(
                ctx,
                result.fold({ "Restored $it settings." }, { it.message ?: "Couldn't read that file." }),
                Toast.LENGTH_LONG,
            ).show()
            if (result.isSuccess) vm.refresh()
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Text("Settings", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(16.dp))

        Text("Appearance", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text("Theme (light, dark, black), colours, headline size and font, rain chart range, and the order of everything on the main screen.", color = muted, fontSize = 14.sp)
        Spacer(Modifier.height(8.dp))
        Button(onClick = onAppearance) { Text("Customise") }

        Spacer(Modifier.height(24.dp)); HorizontalDivider(); Spacer(Modifier.height(24.dp))

        Text("Alerts", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Master switch for all alerts. Pick which ones, their times and thresholds, or make your own, under Choose alerts.",
                Modifier.weight(1f), color = muted, fontSize = 14.sp,
            )
            Spacer(Modifier.width(12.dp))
            Switch(checked = s.alerts, onCheckedChange = { vm.setAlerts(it) })
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Rain countdown: a silent notification that counts down to rain starting or stopping. Swipe it away to hide it for that spell.",
                Modifier.weight(1f), color = muted, fontSize = 14.sp,
            )
            Spacer(Modifier.width(12.dp))
            Switch(checked = s.liveRain && s.alerts, enabled = s.alerts, onCheckedChange = { vm.setLiveRain(it) })
        }
        if (!canNotify && Build.VERSION.SDK_INT >= 33) {
            Spacer(Modifier.height(8.dp))
            Button(onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text("Allow notifications") }
        }
        Spacer(Modifier.height(8.dp))
        Row {
            Button(onClick = onAlerts) { Text("Choose alerts") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = {
                Notifier.show(ctx, 999, Copy.alert(Copy.AlertKind.TEST, s.sweary, emptyMap(), System.currentTimeMillis()))
            }) { Text("Send a test alert") }
        }

        Spacer(Modifier.height(24.dp)); HorizontalDivider(); Spacer(Modifier.height(24.dp))

        Text("Sayings", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            "Press and hold the headline to favourite it, ban it or share it. Pull the main screen down for new words, up to once a minute.",
            color = muted, fontSize = 14.sp,
        )
        SayingList("Favourites", s.words.loved.sorted(), { app.mizzle.data.Words.headlineOf(it) }) { vm.setLoved(it, false) }
        SayingList("Banned", s.words.banned.sorted(), { it }) { vm.setBanned(it, false) }

        Spacer(Modifier.height(24.dp)); HorizontalDivider(); Spacer(Modifier.height(24.dp))

        Text("Background checks", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            "Mizzle checks the weather in the background about every 15 minutes. If alerts or the widget arrive late, " +
                "allow exact timing below, and check this log to see what is happening.",
            color = muted, fontSize = 14.sp,
        )
        val exactOk = remember { mutableStateOf(app.mizzle.work.Alarms.canUseExact(ctx)) }
        androidx.compose.runtime.LaunchedEffect(Unit) {
            exactOk.value = app.mizzle.work.Alarms.canUseExact(ctx)
            app.mizzle.work.Alarms.schedule(ctx)
        }
        if (!exactOk.value && Build.VERSION.SDK_INT >= 31) {
            Spacer(Modifier.height(8.dp))
            Button(onClick = {
                ctx.startActivity(
                    android.content.Intent(
                        android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        android.net.Uri.parse("package:${ctx.packageName}"),
                    ),
                )
            }) { Text("Allow exact timing") }
        }
        // Battery Saver and Doze cut off the network for background apps unless they are on the exemption list.
        val pm = remember { ctx.getSystemService(android.os.PowerManager::class.java) }
        val exempt = remember { mutableStateOf(pm?.isIgnoringBatteryOptimizations(ctx.packageName) == true) }
        val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
        androidx.compose.runtime.DisposableEffect(lifecycle) {
            val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
                if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                    exempt.value = pm?.isIgnoringBatteryOptimizations(ctx.packageName) == true
                    exactOk.value = app.mizzle.work.Alarms.canUseExact(ctx)
                }
            }
            lifecycle.addObserver(obs)
            onDispose { lifecycle.removeObserver(obs) }
        }
        Spacer(Modifier.height(8.dp))
        if (exempt.value) {
            Text("Battery: Mizzle is exempt from battery optimisation, so Battery Saver shouldn't stop background checks.", color = muted, fontSize = 12.sp)
        } else {
            Text("Battery Saver can stop Mizzle checking the weather in the background. Exempting it fixes that.", color = muted, fontSize = 14.sp)
            Spacer(Modifier.height(6.dp))
            Button(onClick = {
                ctx.startActivity(
                    android.content.Intent(
                        android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        android.net.Uri.parse("package:${ctx.packageName}"),
                    ),
                )
            }) { Text("Allow background use") }
        }
        val log by androidx.compose.runtime.produceState(emptyList<String>()) { value = app.mizzle.work.BgLog.read(ctx) }
        Spacer(Modifier.height(8.dp))
        Text(if (log.isEmpty()) "No background checks recorded yet." else log.take(12).joinToString("\n"), color = muted, fontSize = 12.sp)

        Spacer(Modifier.height(24.dp)); HorizontalDivider(); Spacer(Modifier.height(24.dp))

        Text("Minute-by-minute rain (optional)", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            "By default Mizzle uses the Met Office UKV model via Open-Meteo: free, no sign-up, rain in 15-minute steps. " +
                "For minute-by-minute rain over the next hour, paste a free Tomorrow.io API key " +
                "(tomorrow.io → Weather API → free plan). The key stays on this phone.",
            color = muted, fontSize = 14.sp,
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = key,
            onValueChange = { key = it },
            label = { Text("Tomorrow.io API key") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row {
            Button(onClick = { vm.saveTomorrowKey(key) }) { Text("Save") }
            if (s.tomorrowKey.isNotBlank()) {
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { key = ""; vm.saveTomorrowKey("") }) { Text("Remove") }
            }
        }
        Text(
            if (s.tomorrowKey.isNotBlank()) "Using Tomorrow.io, with Met Office as backup." else "Using Met Office via Open-Meteo.",
            color = muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp),
        )

        Spacer(Modifier.height(24.dp)); HorizontalDivider(); Spacer(Modifier.height(24.dp))

        Text("Location", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(s.place?.let { "Last seen near $it." } ?: "No location yet.", color = muted, fontSize = 14.sp)
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = { vm.refresh() }) { Text("Update location now") }

        Spacer(Modifier.height(24.dp)); HorizontalDivider(); Spacer(Modifier.height(24.dp))

        Text("Back up and restore", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            "Saves everything to a file: your Tomorrow.io key, appearance, alerts, custom alerts, saved places and sayings. " +
                "The file includes your API key, so keep it private.",
            color = muted, fontSize = 14.sp,
        )
        Spacer(Modifier.height(8.dp))
        Row {
            Button(onClick = { exportLauncher.launch("mizzle-settings.json") }) { Text("Back up") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) { Text("Restore") }
        }

        Spacer(Modifier.height(24.dp)); HorizontalDivider(); Spacer(Modifier.height(24.dp))

        Text("About", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            "Mizzle: the British word for mist plus drizzle.\n\n" +
                "Weather data by Open-Meteo.com (CC BY 4.0), including Met Office UKV. " +
                "Optional rain nowcast powered by Tomorrow.io. Warnings from the Met Office. " +
                "Radar from RainViewer. Map © OpenStreetMap contributors.",
            color = muted, fontSize = 13.sp,
        )
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun SayingList(title: String, items: List<String>, text: (String) -> String, onRemove: (String) -> Unit) {
    if (items.isEmpty()) return
    Spacer(Modifier.height(12.dp))
    Text("$title (${items.size})", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    items.forEach { item ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(templateText(text(item)), Modifier.weight(1f), fontSize = 14.sp)
            androidx.compose.material3.TextButton(onClick = { onRemove(item) }) { Text("Remove") }
        }
    }
}

/** Reads a backup file, refusing anything implausibly large (a real one is a few KB). */
private fun readCapped(input: java.io.InputStream): String {
    val out = java.io.ByteArrayOutputStream()
    val buf = ByteArray(8192)
    var total = 0
    while (true) {
        val n = input.read(buf)
        if (n < 0) break
        total += n
        require(total <= 1_000_000) { "That file is too big to be a Mizzle backup." }
        out.write(buf, 0, n)
    }
    return out.toByteArray().decodeToString()
}
