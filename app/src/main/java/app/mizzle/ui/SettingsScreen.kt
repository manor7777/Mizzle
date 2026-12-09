package app.mizzle.ui

import android.Manifest
import android.os.Build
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
fun SettingsScreen(vm: MainViewModel, onBack: () -> Unit, onAlerts: () -> Unit) {
    val ctx = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val s = settings ?: return
    var key by rememberSaveable(s.tomorrowKey) { mutableStateOf(s.tomorrowKey) }
    var canNotify by remember { mutableStateOf(Notifier.canNotify(ctx)) }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        canNotify = Notifier.canNotify(ctx)
    }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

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
