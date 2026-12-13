package nl.arnoldkolkman.laadwacht.ui.status

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import nl.arnoldkolkman.laadwacht.data.ChargingRepository
import nl.arnoldkolkman.laadwacht.data.db.FavoriteDao
import nl.arnoldkolkman.laadwacht.data.db.FavoriteEntity
import nl.arnoldkolkman.laadwacht.data.diagnostics.Diagnostics
import nl.arnoldkolkman.laadwacht.data.diagnostics.DiagnosticsRepository
import nl.arnoldkolkman.laadwacht.data.settings.SettingsRepository
import nl.arnoldkolkman.laadwacht.data.source.DataSourceType
import nl.arnoldkolkman.laadwacht.domain.Geo
import nl.arnoldkolkman.laadwacht.geofence.GeofenceManager
import nl.arnoldkolkman.laadwacht.location.LocationProvider
import javax.inject.Inject

data class StatusUiState(
    val diagnostics: Diagnostics = Diagnostics(),
    val favorites: List<FavoriteEntity> = emptyList(),
    val dataSource: String = "",
    val busy: Boolean = false,
)

@HiltViewModel
class StatusViewModel @Inject constructor(
    diagnosticsRepo: DiagnosticsRepository,
    favoriteDao: FavoriteDao,
    settings: SettingsRepository,
    private val geofences: GeofenceManager,
    private val repository: ChargingRepository,
    private val locationProvider: LocationProvider,
) : ViewModel() {

    private val busy = MutableStateFlow(false)

    val state: StateFlow<StatusUiState> = combine(
        diagnosticsRepo.diagnostics, favoriteDao.observeAll(), settings.settings, busy,
    ) { d, favs, s, b ->
        StatusUiState(d, favs, DataSourceType.fromId(s.dataSourceId).label, b)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatusUiState())

    fun reRegister() = work { geofences.sync() }

    /** Kleine testcall rond de huidige positie; het resultaat verschijnt bij "Laatste API-call". */
    fun testApi() = work {
        val me = locationProvider.lastKnown() ?: LocationProvider.FALLBACK
        repository.locationsIn(Geo.boxAround(me.latitude, me.longitude, 1_000.0))
    }

    private fun work(block: suspend () -> Unit) {
        viewModelScope.launch {
            busy.value = true
            try { block() } finally { busy.value = false }
        }
    }
}
