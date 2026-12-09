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
import android.graphics.Color
import androidx.activity.SystemBarStyle
import androidx.compose.foundation.isSystemInDarkTheme
import app.mizzle.ui.AlertsScreen
import app.mizzle.ui.AppearanceScreen
import app.mizzle.ui.isDark
import app.mizzle.ui.HomeScreen
import app.mizzle.ui.SearchScreen
import app.mizzle.ui.MainViewModel
import app.mizzle.ui.MizzleTheme
import app.mizzle.ui.RadarScreen
import app.mizzle.ui.SettingsScreen
import app.mizzle.work.Notifier

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: MainViewModel = viewModel()
            val ap by vm.appearance.collectAsStateWithLifecycle()
            val dark = isDark(ap.theme, isSystemInDarkTheme())
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
                else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            MizzleTheme(ap) { MizzleRoot(vm) }
        }
    }
}

@Composable
private fun MizzleRoot(vm: MainViewModel) {
    val ctx = LocalContext.current
    var screen by rememberSaveable { mutableStateOf("home") }
    var askedOnce by rememberSaveable { mutableStateOf(false) }
    var askedNotif by rememberSaveable { mutableStateOf(false) }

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
            // Location was granted earlier (or this is a re-launch): still ask once for notifications.
            if (Build.VERSION.SDK_INT >= 33 && !Notifier.canNotify(ctx) && !askedNotif) {
                askedNotif = true
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refreshIfStale() }

    BackHandler(enabled = screen != "home") { screen = if (screen == "alerts" || screen == "appearance") "settings" else "home" }

    when (screen) {
        "settings" -> SettingsScreen(vm, onBack = { screen = "home" }, onAlerts = { screen = "alerts" }, onAppearance = { screen = "appearance" })
        "appearance" -> AppearanceScreen(vm) { screen = "settings" }
        "alerts" -> AlertsScreen(vm) { screen = "settings" }
        "search" -> SearchScreen(vm) { screen = "home" }
        "radar" -> {
            val s by vm.settings.collectAsStateWithLifecycle()
            val v by vm.viewing.collectAsStateWithLifecycle()
            RadarScreen(v?.lat ?: s?.lat ?: 51.5074, v?.lon ?: s?.lon ?: -0.1278) { screen = "home" }
        }
        else -> HomeScreen(
            vm = vm,
            onSettings = { screen = "settings" },
            onRadar = { screen = "radar" },
            onAskLocation = askLocation,
            onSearch = { screen = "search" },
        )
    }
}
