package app.mizzle.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.mizzle.data.Keys
import app.mizzle.data.Locator
import app.mizzle.data.Settings
import app.mizzle.data.WeatherBundle
import app.mizzle.data.WeatherRepository
import app.mizzle.data.editPrefs
import app.mizzle.data.settings
import app.mizzle.data.settingsFlow
import app.mizzle.widget.WidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState {
    data object Loading : UiState
    data class Error(val message: String) : UiState
    data class Ready(val bundle: WeatherBundle) : UiState
}

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx get() = getApplication<Application>()

    val settings: StateFlow<Settings?> = ctx.settingsFlow().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _state = MutableStateFlow<UiState>(UiState.Loading)
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    /** True when we have no location at all and are showing London. */
    private val _fallbackLocation = MutableStateFlow(false)
    val fallbackLocation: StateFlow<Boolean> = _fallbackLocation.asStateFlow()

    private val _transientError = MutableStateFlow<String?>(null)
    val transientError: StateFlow<String?> = _transientError.asStateFlow()

    private var lastLoaded = 0L

    fun refreshIfStale() {
        if (System.currentTimeMillis() - lastLoaded > 10 * 60_000L && !_refreshing.value) refresh()
    }

    fun refresh() {
        if (_refreshing.value) return
        viewModelScope.launch {
            _refreshing.value = true
            _transientError.value = null
            try {
                val s = ctx.settings()
                var lat = s.lat
                var lon = s.lon
                val loc = Locator.current(ctx)
                if (loc != null) {
                    val la = loc.latitude
                    val lo = loc.longitude
                    lat = la
                    lon = lo
                    val (place, area) = Locator.placeName(ctx, la, lo)
                    ctx.editPrefs {
                        it[Keys.LAT] = la
                        it[Keys.LON] = lo
                        if (place != null) it[Keys.PLACE] = place
                        if (area != null) it[Keys.AREA] = area
                    }
                }
                _fallbackLocation.value = lat == null || lon == null
                val bundle = WeatherRepository.load(lat ?: 51.5074, lon ?: -0.1278, s.tomorrowKey)
                _state.value = UiState.Ready(bundle)
                lastLoaded = System.currentTimeMillis()
                WidgetUpdater.update(ctx, bundle, ctx.settings())
            } catch (e: Exception) {
                val msg = "Couldn't reach the weather. Check your connection and pull to refresh."
                if (_state.value is UiState.Ready) _transientError.value = msg else _state.value = UiState.Error(msg)
            } finally {
                _refreshing.value = false
            }
        }
    }

    /** The Easter egg. Returns the new state. */
    fun toggleSweary(): Boolean {
        val on = !(settings.value?.sweary ?: false)
        viewModelScope.launch {
            ctx.editPrefs { it[Keys.SWEARY] = on }
            (state.value as? UiState.Ready)?.let { WidgetUpdater.update(ctx, it.bundle, ctx.settings()) }
        }
        return on
    }

    fun saveTomorrowKey(key: String) {
        viewModelScope.launch {
            ctx.editPrefs { it[Keys.TOMORROW_KEY] = key.trim() }
            lastLoaded = 0
            refresh()
        }
    }

    fun setAlerts(enabled: Boolean) {
        viewModelScope.launch { ctx.editPrefs { it[Keys.ALERTS] = enabled } }
    }
}
