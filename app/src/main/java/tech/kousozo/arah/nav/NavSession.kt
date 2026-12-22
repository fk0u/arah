package tech.kousozo.arah.nav

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import tech.kousozo.arah.core.LatLon
import tech.kousozo.arah.domain.InstructionText
import tech.kousozo.arah.domain.NavSnapshot
import tech.kousozo.arah.domain.Place
import tech.kousozo.arah.domain.Route

/** Rute yang mau dinavigasikan, diserahkan dari UI ke [NavigationService]. */
data class PlannedRoute(val route: Route, val destination: Place)

sealed interface NavUiState {
    data object Idle : NavUiState

    data class Active(
        val route: Route,
        val destination: Place,
        val position: LatLon?,
        val snapshot: NavSnapshot?,
        val currentLine: InstructionText.Line?,
        val waitingForGps: Boolean,
        val rerouting: Boolean,
        val status: String?,
        val simulating: Boolean = false,
    ) : NavUiState

    data class Finished(val message: String) : NavUiState
}

/** Penghubung satu proses antara service navigasi dan UI. */
object NavSession {
    private val _state = MutableStateFlow<NavUiState>(NavUiState.Idle)
    val state: StateFlow<NavUiState> = _state.asStateFlow()

    @Volatile
    var planned: PlannedRoute? = null

    internal fun publish(state: NavUiState) {
        _state.value = state
    }

    fun clearFinished() {
        if (_state.value is NavUiState.Finished) _state.value = NavUiState.Idle
    }
}
