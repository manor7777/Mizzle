package app.mizzle.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.mizzle.data.AlertConfig
import app.mizzle.data.Appearance
import app.mizzle.data.appearanceFlow
import app.mizzle.data.saveAppearance
import app.mizzle.data.CustomRule
import app.mizzle.data.Keys
import app.mizzle.data.Place
import app.mizzle.data.PlaceSearch
import app.mizzle.data.RuleKind
import app.mizzle.data.RuleSetting
import app.mizzle.data.addRecentPlace
import app.mizzle.data.alertConfigFlow
import app.mizzle.data.recentPlacesFlow
import app.mizzle.data.savedPlacesFlow
import app.mizzle.data.toggleSavedPlace
import app.mizzle.data.removeRecentPlace
import app.mizzle.data.saveCustomRules
import app.mizzle.data.saveRule
import app.mizzle.data.Locator
import app.mizzle.data.Settings
import app.mizzle.data.WeatherBundle
import app.mizzle.data.WeatherRepository
import app.mizzle.data.attempt
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import app.mizzle.data.editPrefs
import app.mizzle.data.settings
import app.mizzle.data.setBanned
import app.mizzle.data.setLoved
import app.mizzle.data.settingsFlow
import app.mizzle.data.shuffleWords
import app.mizzle.widget.WidgetRefresher
import app.mizzle.widget.WidgetUpdater
import app.mizzle.work.LiveRain
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState {
    data object Loading : UiState
    data class Error(val message: String) : UiState
    data class Ready(val bundle: WeatherBundle) : UiState
}

const val REFRESHING = "REFRESHING"

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx get() = getApplication<Application>()

    val settings: StateFlow<Settings?> = ctx.settingsFlow().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val alertConfig: StateFlow<AlertConfig?> = ctx.alertConfigFlow().stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val appearance: StateFlow<Appearance> = ctx.appearanceFlow().stateIn(viewModelScope, SharingStarted.Eagerly, Appearance())

    fun saveAppearance(a: Appearance) {
        viewModelScope.launch { ctx.saveAppearance(a) }
    }

    val savedPlaces: StateFlow<List<Place>> = ctx.savedPlacesFlow().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val recentPlaces: StateFlow<List<Place>> = ctx.recentPlacesFlow().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** A searched place being viewed, or null for "my location". */
    private val _viewing = MutableStateFlow<Place?>(null)
    val viewing: StateFlow<Place?> = _viewing.asStateFlow()

    private val _results = MutableStateFlow<List<Place>>(emptyList())
    val searchResults: StateFlow<List<Place>> = _results.asStateFlow()
    private val _searching = MutableStateFlow(false)
    val searching: StateFlow<Boolean> = _searching.asStateFlow()
    private var searchJob: Job? = null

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
    private var refreshJob: Job? = null

    /** A refresh asked for while one was running: run once more when it finishes (e.g. a new API key). */
    private var followUp = false
    private var followUpForce = false

    /** What the pull panel says while it rests open, or null when closed. */
    private val _pull = MutableStateFlow<String?>(null)
    val pull: StateFlow<String?> = _pull.asStateFlow()

    /** Pull to refresh: new words straight away (at most once a minute), new weather, then how it went. */
    fun pullRefresh() {
        if (_pull.value != null) return
        _pull.value = REFRESHING
        viewModelScope.launch {
            try {
                val started = System.currentTimeMillis()
                attempt { ctx.shuffleWords(started) }
                refresh(force = true)
                _refreshing.first { !it }
                // The widget shows the same words, even if the weather didn't load or belongs to another place.
                launch { WidgetRefresher.redraw(ctx) }
                // Long enough to read.
                delay((700 - (System.currentTimeMillis() - started)).coerceAtLeast(0))
                val b = (_state.value as? UiState.Ready)?.bundle
                _pull.value = when {
                    b == null || _transientError.value != null -> "NO CONNECTION"
                    System.currentTimeMillis() - b.fetchedAtMillis > 3 * 60_000L -> "OFFLINE, SAVED WEATHER"
                    b.fromNetwork -> "UPDATED"
                    else -> "UP TO DATE"
                }
                delay(900)
            } finally {
                _pull.value = null
            }
        }
    }

    fun setLoved(key: String, on: Boolean) = changeWords { ctx.setLoved(key, on) }

    fun setBanned(part: String, on: Boolean) = changeWords { ctx.setBanned(part, on) }

    private fun changeWords(block: suspend () -> Unit) {
        viewModelScope.launch { block(); WidgetRefresher.redraw(ctx) }
    }

    fun setLiveRain(on: Boolean) {
        viewModelScope.launch {
            ctx.editPrefs { it[Keys.LIVE_RAIN] = on }
            updateLiveRain()
        }
    }

    /** Shows or hides the countdown now rather than at the next check. Only for home weather. */
    private suspend fun updateLiveRain() {
        val s = ctx.settings()
        if (!s.alerts || !s.liveRain) LiveRain.cancel(ctx)
        else if (_viewing.value == null) (state.value as? UiState.Ready)?.let { WidgetUpdater.update(ctx, it.bundle, s) }
    }

    fun refreshIfStale() {
        if (System.currentTimeMillis() - lastLoaded > 10 * 60_000L && !_refreshing.value) refresh()
    }

    fun refresh(force: Boolean = false) {
        if (_refreshing.value) {
            followUp = true
            followUpForce = followUpForce || force
            return
        }
        val job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            _refreshing.value = true
            _transientError.value = null
            try {
                val s = ctx.settings()
                // Show the last known weather straight away while the fresh load runs.
                if (_state.value !is UiState.Ready) {
                    val cp = _viewing.value
                    val cl = cp?.lat ?: s.lat
                    val cn = cp?.lon ?: s.lon
                    if (cl != null && cn != null) {
                        attempt { WeatherRepository.load(cl, cn, s.tomorrowKey, cacheOnly = true) }
                            .getOrNull()?.let { _state.value = UiState.Ready(it) }
                    }
                }
                val viewingPlace = _viewing.value
                if (viewingPlace != null) {
                    _fallbackLocation.value = false
                    _state.value = UiState.Ready(WeatherRepository.load(viewingPlace.lat, viewingPlace.lon, s.tomorrowKey, force))
                    lastLoaded = System.currentTimeMillis()
                    return@launch
                }
                var lat = s.lat
                var lon = s.lon
                val loc = Locator.current(ctx)
                if (loc != null) {
                    val la = loc.latitude
                    val lo = loc.longitude
                    lat = la
                    lon = lo
                    // Only look the address up again if we've actually moved (~1 km).
                    val moved = s.lat == null || s.lon == null || s.place == null ||
                        abs(s.lat - la) > 0.01 || abs(s.lon - lo) > 0.01
                    if (moved) {
                        val (place, area) = Locator.placeName(ctx, la, lo)
                        ctx.editPrefs {
                            it[Keys.LAT] = la
                            it[Keys.LON] = lo
                            if (place != null) it[Keys.PLACE] = place
                            if (area != null) it[Keys.AREA] = area
                        }
                    }
                }
                _fallbackLocation.value = lat == null || lon == null
                val bundle = WeatherRepository.load(lat ?: 51.5074, lon ?: -0.1278, s.tomorrowKey, force)
                _state.value = UiState.Ready(bundle)
                lastLoaded = System.currentTimeMillis()
                WidgetUpdater.update(ctx, bundle, ctx.settings())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = "Couldn't reach the weather. Check your connection and pull to refresh."
                if (_state.value is UiState.Ready) _transientError.value = msg else _state.value = UiState.Error(msg)
            } finally {
                // A newer refresh may have taken over; only the current one clears the flag.
                if (refreshJob === coroutineContext[Job]) {
                    _refreshing.value = false
                    if (followUp) {
                        val again = followUpForce
                        followUp = false
                        followUpForce = false
                        refresh(again)
                    }
                }
            }
        }
        refreshJob = job
        job.start()
    }

    /** The Easter egg. Returns the new state. */
    fun toggleSweary(): Boolean {
        val on = !(settings.value?.sweary ?: false)
        viewModelScope.launch {
            ctx.editPrefs { it[Keys.SWEARY] = on }
            // Only refresh the widget from home weather, not a searched place.
            if (_viewing.value == null) {
                (state.value as? UiState.Ready)?.let { WidgetUpdater.update(ctx, it.bundle, ctx.settings()) }
            }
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

    fun search(query: String) {
        searchJob?.cancel()
        if (query.trim().length < 2) { _results.value = emptyList(); _searching.value = false; return }
        searchJob = viewModelScope.launch {
            delay(350)
            _searching.value = true
            _results.value = attempt { PlaceSearch.search(query) }.getOrDefault(emptyList())
            _searching.value = false
        }
    }

    fun view(place: Place?) {
        _viewing.value = place
        // Drop any refresh still running for the previous place.
        refreshJob?.cancel()
        _refreshing.value = false
        followUp = false
        followUpForce = false
        if (place != null) viewModelScope.launch { ctx.addRecentPlace(place, recentPlaces.value) }
        _state.value = UiState.Loading
        lastLoaded = 0
        refresh()
    }

    fun toggleSaved(place: Place) {
        viewModelScope.launch { ctx.toggleSavedPlace(place, savedPlaces.value) }
    }

    fun forgetPlace(place: Place) {
        viewModelScope.launch { ctx.removeRecentPlace(place, recentPlaces.value) }
    }

    fun saveRule(kind: RuleKind, setting: RuleSetting) {
        viewModelScope.launch { ctx.saveRule(kind, setting) }
    }

    fun saveCustom(rule: CustomRule) {
        val list = alertConfig.value?.custom.orEmpty()
        val updated = if (list.any { it.id == rule.id }) list.map { if (it.id == rule.id) rule else it } else list + rule
        viewModelScope.launch { ctx.saveCustomRules(updated) }
    }

    fun deleteCustom(rule: CustomRule) {
        viewModelScope.launch { ctx.saveCustomRules(alertConfig.value?.custom.orEmpty().filter { it.id != rule.id }) }
    }

    fun setAlerts(enabled: Boolean) {
        viewModelScope.launch { ctx.editPrefs { it[Keys.ALERTS] = enabled }; updateLiveRain() }
    }
}
