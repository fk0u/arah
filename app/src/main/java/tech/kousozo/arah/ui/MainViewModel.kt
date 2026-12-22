package tech.kousozo.arah.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tech.kousozo.arah.core.ApiResult
import tech.kousozo.arah.core.LatLon
import tech.kousozo.arah.core.SimpleLocationListener
import tech.kousozo.arah.data.PhotonGeocoder
import tech.kousozo.arah.data.ValhallaRouter
import tech.kousozo.arah.domain.Place
import tech.kousozo.arah.domain.Route
import tech.kousozo.arah.domain.TravelMode
import tech.kousozo.arah.nav.NavSession
import tech.kousozo.arah.nav.NavUiState
import tech.kousozo.arah.nav.NavigationService
import tech.kousozo.arah.nav.PlannedRoute
import tech.kousozo.arah.settings.AppSettings

data class PlannerState(
    val query: String = "",
    val searching: Boolean = false,
    val results: List<Place> = emptyList(),
    val selected: Place? = null,
    val mode: TravelMode = TravelMode.MOTORCYCLE,
    val routing: Boolean = false,
    val route: Route? = null,
    val myLocation: LatLon? = null,
    val arrows: Boolean = true,
    val earlyAlerts: Boolean = true,
    val watchHud: Boolean = true,
    val liveUpdates: Boolean = false,
    val watchMediaHud: Boolean = true,
    val message: String? = null,
)

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val settings = AppSettings(app)
    private val geocoder = PhotonGeocoder()
    private val router = ValhallaRouter()

    private val _planner = MutableStateFlow(
        PlannerState(
            mode = settings.mode,
            arrows = settings.arrows,
            earlyAlerts = settings.earlyAlerts,
            watchHud = settings.watchHud,
            liveUpdates = settings.liveUpdates,
            watchMediaHud = settings.watchMediaHud,
        ),
    )
    val planner: StateFlow<PlannerState> = _planner.asStateFlow()
    val nav: StateFlow<NavUiState> = NavSession.state

    private var searchJob: Job? = null
    private var routeJob: Job? = null
    private var pendingRouteAfterFix = false

    fun onQueryChange(query: String) {
        _planner.update {
            val keep = it.selected?.name == query
            it.copy(query = query, selected = if (keep) it.selected else null, route = if (keep) it.route else null)
        }
        searchJob?.cancel()
        if (query.trim().length < PhotonGeocoder.MIN_QUERY) {
            _planner.update { it.copy(results = emptyList(), searching = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            _planner.update { it.copy(searching = true) }
            val result = geocoder.search(query, _planner.value.myLocation)
            _planner.update { state ->
                when (result) {
                    is ApiResult.Ok -> state.copy(
                        searching = false,
                        results = result.value,
                        message = if (result.value.isEmpty()) "Tempat tidak ditemukan" else null,
                    )
                    is ApiResult.Err -> state.copy(searching = false, message = result.message)
                }
            }
        }
    }

    fun selectPlace(place: Place) {
        searchJob?.cancel()
        NavSession.clearFinished()
        _planner.update { it.copy(selected = place, query = place.name, results = emptyList(), searching = false) }
        computeRoute()
    }

    fun setMode(mode: TravelMode) {
        if (mode == _planner.value.mode) return
        settings.mode = mode
        _planner.update { it.copy(mode = mode) }
        if (_planner.value.selected != null) computeRoute()
    }

    fun setArrows(enabled: Boolean) {
        settings.arrows = enabled
        _planner.update { it.copy(arrows = enabled) }
    }

    fun setEarlyAlerts(enabled: Boolean) {
        settings.earlyAlerts = enabled
        _planner.update { it.copy(earlyAlerts = enabled) }
    }

    fun setWatchHud(enabled: Boolean) {
        settings.watchHud = enabled
        _planner.update { it.copy(watchHud = enabled) }
    }

    fun setLiveUpdates(enabled: Boolean) {
        settings.liveUpdates = enabled
        _planner.update { it.copy(liveUpdates = enabled) }
    }

    fun setWatchMediaHud(enabled: Boolean) {
        settings.watchMediaHud = enabled
        _planner.update { it.copy(watchMediaHud = enabled) }
    }

    fun sendMediaKey(context: Context, keyCode: Int) = NavigationService.sendMediaKey(context, keyCode)

    fun clearRoute() {
        routeJob?.cancel()
        _planner.update { it.copy(selected = null, route = null, routing = false, query = "", results = emptyList()) }
    }

    fun computeRoute() {
        val state = _planner.value
        val destination = state.selected ?: return
        val from = state.myLocation
        if (from == null) {
            pendingRouteAfterFix = true
            _planner.update { it.copy(message = "Menunggu lokasi HP…") }
            refreshLocation()
            return
        }
        routeJob?.cancel()
        routeJob = viewModelScope.launch {
            _planner.update { it.copy(routing = true, route = null) }
            val result = router.route(from, destination.position, state.mode)
            _planner.update { s ->
                when (result) {
                    is ApiResult.Ok -> s.copy(routing = false, route = result.value)
                    is ApiResult.Err -> s.copy(routing = false, message = result.message)
                }
            }
        }
    }

    /** Mulai navigasi. Mengembalikan pesan error kalau belum bisa dimulai. */
    fun startNavigation(context: Context): Boolean {
        val state = _planner.value
        val route = state.route
        val destination = state.selected
        if (route == null || destination == null) {
            _planner.update { it.copy(message = "Pilih tujuan dulu") }
            return false
        }
        if (!hasLocationPermission(context)) {
            _planner.update { it.copy(message = "Izinkan lokasi dulu") }
            return false
        }
        NavigationService.start(context, PlannedRoute(route, destination))
        return true
    }

    fun stopNavigation(context: Context) = NavigationService.stop(context)

    fun toggleSimulation(context: Context) = NavigationService.toggleSimulation(context)

    fun clearMessage() = _planner.update { it.copy(message = null) }

    fun dismissFinished() = NavSession.clearFinished()

    @SuppressLint("MissingPermission")
    fun refreshLocation() {
        val ctx = getApplication<Application>()
        if (!hasLocationPermission(ctx)) return
        val lm = ctx.getSystemService(LocationManager::class.java) ?: return
        val providers = try {
            lm.getProviders(true)
        } catch (e: SecurityException) {
            return
        }
        val last = providers
            .mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
            .maxByOrNull { it.time }
        last?.let(::onLocation)
        val provider = when {
            LocationManager.GPS_PROVIDER in providers -> LocationManager.GPS_PROVIDER
            LocationManager.NETWORK_PROVIDER in providers -> LocationManager.NETWORK_PROVIDER
            else -> providers.firstOrNull { it != LocationManager.PASSIVE_PROVIDER }
        }
        if (provider == null) {
            if (last == null) _planner.update { it.copy(message = "Lokasi HP mati. Nyalakan GPS dulu") }
            return
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                lm.getCurrentLocation(provider, null, ctx.mainExecutor) { location ->
                    if (location != null) onLocation(location)
                }
            } else {
                @Suppress("DEPRECATION")
                lm.requestSingleUpdate(provider, SimpleLocationListener(::onLocation), Looper.getMainLooper())
            }
        } catch (e: SecurityException) {
            _planner.update { it.copy(message = "Izin lokasi ditolak") }
        } catch (e: IllegalArgumentException) {
            // Provider hilang di antara pengecekan dan request; lokasi terakhir tetap dipakai.
        }
    }

    private fun onLocation(location: Location) {
        val position = runCatching { LatLon(location.latitude, location.longitude) }.getOrNull() ?: return
        _planner.update { it.copy(myLocation = position) }
        if (pendingRouteAfterFix) {
            pendingRouteAfterFix = false
            computeRoute()
        }
    }

    private fun hasLocationPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    private companion object {
        const val SEARCH_DEBOUNCE_MS = 450L
    }
}
