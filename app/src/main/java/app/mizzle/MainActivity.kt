package app.mizzle

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.mizzle.data.Locator
import app.mizzle.ui.HomeScreen
import app.mizzle.ui.MainViewModel
import app.mizzle.ui.MizzleTheme
import app.mizzle.ui.RadarScreen
import app.mizzle.ui.SettingsScreen
import app.mizzle.work.Notifier

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MizzleTheme { MizzleRoot() } }
    }
}

@Composable
private fun MizzleRoot(vm: MainViewModel = viewModel()) {
    val ctx = LocalContext.current
    var screen by rememberSaveable { mutableStateOf("home") }
    var askedOnce by rememberSaveable { mutableStateOf(false) }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        vm.refresh()
        if (Build.VERSION.SDK_INT >= 33 && !Notifier.canNotify(ctx)) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val askLocation = {
        locationLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
    }

    LaunchedEffect(Unit) {
        if (!Locator.hasPermission(ctx) && !askedOnce) {
            askedOnce = true
            askLocation()
        } else {
            vm.refresh()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refreshIfStale() }

    BackHandler(enabled = screen != "home") { screen = "home" }

    when (screen) {
        "settings" -> SettingsScreen(vm) { screen = "home" }
        "radar" -> {
            val s by vm.settings.collectAsStateWithLifecycle()
            RadarScreen(s?.lat ?: 51.5074, s?.lon ?: -0.1278) { screen = "home" }
        }
        else -> HomeScreen(
            vm = vm,
            onSettings = { screen = "settings" },
            onRadar = { screen = "radar" },
            onAskLocation = askLocation,
        )
    }
}
