package app.mizzle.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import app.mizzle.data.Http
import kotlinx.coroutines.delay
import org.json.JSONObject
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.MapTileProviderBasic
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.TilesOverlay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class RadarFrame(val timeSec: Long, val path: String, val host: String, val forecast: Boolean) {
    fun tileSource() = XYTileSource("rv$timeSec", 0, 7, 256, "/2/1_1.png", arrayOf("$host$path/256/"))
}

object RainViewer {
    suspend fun frames(): List<RadarFrame> {
        val j = JSONObject(Http.get("https://api.rainviewer.com/public/weather-maps.json"))
        val host = j.getString("host")
        val radar = j.getJSONObject("radar")
        fun read(key: String, fc: Boolean): List<RadarFrame> {
            val arr = radar.optJSONArray(key) ?: return emptyList()
            return (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                RadarFrame(o.getLong("time"), o.getString("path"), host, fc)
            }
        }
        return read("past", false) + read("nowcast", true)
    }
}

@Composable
fun RadarScreen(lat: Double, lon: Double, onBack: () -> Unit) {
    val ctx = LocalContext.current
    remember {
        Configuration.getInstance().apply {
            userAgentValue = ctx.packageName
            osmdroidBasePath = File(ctx.cacheDir, "osmdroid")
            osmdroidTileCache = File(ctx.cacheDir, "osmdroid/tiles")
        }
    }
    var frames by remember { mutableStateOf<List<RadarFrame>>(emptyList()) }
    var index by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    val mapView = remember {
        MapView(ctx).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            minZoomLevel = 4.0
            maxZoomLevel = 11.0
            controller.setZoom(7.0)
            controller.setCenter(GeoPoint(lat, lon))
            overlays.add(Marker(this).apply {
                position = GeoPoint(lat, lon)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                title = "You"
            })
        }
    }

    LaunchedEffect(Unit) {
        runCatching { RainViewer.frames() }
            .onSuccess { frames = it; index = it.indexOfLast { f -> !f.forecast }.coerceAtLeast(0) }
            .onFailure { error = "Couldn't load radar." }
    }

    val radarOverlays = remember(frames) {
        frames.map { f ->
            TilesOverlay(MapTileProviderBasic(ctx, f.tileSource()), ctx).apply {
                setLoadingBackgroundColor(android.graphics.Color.TRANSPARENT)
                setLoadingLineColor(android.graphics.Color.TRANSPARENT)
                isEnabled = false
            }
        }
    }

    DisposableEffect(radarOverlays) {
        radarOverlays.forEach { mapView.overlays.add(0, it) }
        onDispose {
            radarOverlays.forEach {
                mapView.overlays.remove(it)
                it.onDetach(mapView)
            }
        }
    }

    LaunchedEffect(index, radarOverlays) {
        radarOverlays.forEachIndexed { i, o -> o.isEnabled = i == index }
        mapView.invalidate()
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(playing, frames) {
        // Only animate while the screen is actually visible.
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (playing && frames.isNotEmpty()) {
                delay(if (index == frames.lastIndex) 1600 else 600)
                index = (index + 1) % frames.size
            }
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { mapView.onResume() }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { mapView.onPause() }

    DisposableEffect(Unit) {
        onDispose {
            mapView.onPause()
            mapView.onDetach()
        }
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())

        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.padding(12.dp).clip(CircleShape).background(MaterialTheme.colorScheme.background),
            ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }

            Spacer(Modifier.weight(1f))

            Column(
                Modifier
                    .padding(12.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.92f))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                val f = frames.getOrNull(index)
                val label = when {
                    error != null -> error!!
                    f == null -> "Loading radar…"
                    else -> SimpleDateFormat("HH:mm", Locale.UK).format(Date(f.timeSec * 1000)) +
                        if (f.forecast) "  (forecast)" else ""
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { playing = !playing }) {
                        if (playing) Text("❚❚", fontWeight = FontWeight.Bold)
                        else Icon(Icons.Filled.PlayArrow, contentDescription = "Play")
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
                if (frames.size > 1) {
                    Slider(
                        value = index.toFloat(),
                        onValueChange = { playing = false; index = it.toInt().coerceIn(0, frames.lastIndex) },
                        valueRange = 0f..frames.lastIndex.toFloat(),
                        steps = (frames.size - 2).coerceAtLeast(0),
                    )
                }
                Text(
                    "Radar: RainViewer · Map © OpenStreetMap contributors",
                    fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
