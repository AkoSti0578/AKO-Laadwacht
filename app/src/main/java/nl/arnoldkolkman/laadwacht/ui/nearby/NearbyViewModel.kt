package nl.arnoldkolkman.laadwacht.ui.nearby

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.arnoldkolkman.laadwacht.data.ChargingRepository
import nl.arnoldkolkman.laadwacht.data.settings.SettingsRepository
import nl.arnoldkolkman.laadwacht.domain.Geo
import nl.arnoldkolkman.laadwacht.domain.LocationFilter
import nl.arnoldkolkman.laadwacht.domain.LocationItem
import nl.arnoldkolkman.laadwacht.domain.LocationListBuilder
import nl.arnoldkolkman.laadwacht.location.LocationProvider
import nl.arnoldkolkman.laadwacht.model.BoundingBox
import nl.arnoldkolkman.laadwacht.model.ChargingLocation
import nl.arnoldkolkman.laadwacht.model.LatLon
import java.time.Instant
import javax.inject.Inject

data class NearbyUiState(
    val items: List<LocationItem> = emptyList(),
    val myLocation: LatLon? = null,
    /** Middelpunt van het opgehaalde gebied. */
    val center: LatLon? = null,
    val area: BoundingBox? = null,
    val loading: Boolean = false,
    val error: String? = null,
    val fetchedAt: Instant? = null,
    val filter: LocationFilter = LocationFilter(),
    val hasLocationPermission: Boolean = false,
)

@HiltViewModel
class NearbyViewModel @Inject constructor(
    private val repository: ChargingRepository,
    private val settings: SettingsRepository,
    private val locationProvider: LocationProvider,
) : ViewModel() {

    private data class Raw(
        val locations: List<ChargingLocation> = emptyList(),
        val myLocation: LatLon? = null,
        val center: LatLon? = null,
        val area: BoundingBox? = null,
        val loading: Boolean = false,
        val error: String? = null,
        val fetchedAt: Instant? = null,
    )

    private val raw = MutableStateFlow(Raw())
    private var fetchJob: Job? = null

    val state: StateFlow<NearbyUiState> = combine(raw, settings.settings.map { it.filter }) { r, filter ->
        NearbyUiState(
            items = LocationListBuilder.build(r.locations, filter, r.myLocation ?: r.center),
            myLocation = r.myLocation,
            center = r.center,
            area = r.area,
            loading = r.loading,
            error = r.error,
            fetchedAt = r.fetchedAt,
            filter = filter,
            hasLocationPermission = locationProvider.hasLocationPermission(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NearbyUiState())

    init {
        refreshAroundMe()
    }

    /** Haalt de huidige positie op en laadt de laadpalen in een straal van [RADIUS_M]. */
    fun refreshAroundMe() {
        fetchJob?.cancel()
        fetchJob = viewModelScope.launch {
            raw.update { it.copy(loading = true, error = null) }
            val me = locationProvider.current()
            val center = me ?: raw.value.center ?: LocationProvider.FALLBACK
            raw.update { it.copy(myLocation = me ?: it.myLocation) }
            load(Geo.boxAround(center.latitude, center.longitude, RADIUS_M), center)
        }
    }

    /** Herladen voor hetzelfde gebied (pull-to-refresh). */
    fun refresh() {
        val area = raw.value.area ?: return refreshAroundMe()
        val center = raw.value.center ?: return refreshAroundMe()
        fetchJob?.cancel()
        fetchJob = viewModelScope.launch {
            raw.update { it.copy(myLocation = locationProvider.lastKnown() ?: it.myLocation) }
            load(area, center)
        }
    }

    /** Kaart is verschoven of ingezoomd. Wacht even voordat er een call gaat (debounce). */
    fun onMapAreaChanged(box: BoundingBox) {
        val current = raw.value.area
        if (current != null && current.contains(box.minLat, box.minLon) && current.contains(box.maxLat, box.maxLon) &&
            box.areaDeg2 > current.areaDeg2 * 0.25
        ) return // valt binnen wat we al hebben
        fetchJob?.cancel()
        fetchJob = viewModelScope.launch {
            delay(600)
            if (box.areaDeg2 > Geo.MAX_BBOX_AREA_DEG2) {
                raw.update { it.copy(error = "Zoom verder in om laadpalen te laden") }
                return@launch
            }
            val center = LatLon((box.minLat + box.maxLat) / 2, (box.minLon + box.maxLon) / 2)
            // iets ruimer ophalen zodat klein schuiven geen nieuwe call kost
            val padLat = (box.maxLat - box.minLat) * 0.25
            val padLon = (box.maxLon - box.minLon) * 0.25
            val padded = BoundingBox(box.minLon - padLon, box.minLat - padLat, box.maxLon + padLon, box.maxLat + padLat)
            load(if (padded.areaDeg2 <= Geo.MAX_BBOX_AREA_DEG2) padded else box, center)
        }
    }

    fun setFilter(filter: LocationFilter) {
        viewModelScope.launch { settings.setFilter(filter) }
    }

    private suspend fun load(box: BoundingBox, center: LatLon) {
        raw.update { it.copy(loading = true, error = null) }
        repository.locationsIn(box)
            .onSuccess { list ->
                raw.update {
                    it.copy(
                        locations = list, center = center, area = box, loading = false,
                        fetchedAt = Instant.now(),
                        error = if (list.size >= 1000) "Max. 1000 locaties: zoom in voor alles" else null,
                    )
                }
            }
            .onFailure { e ->
                raw.update { it.copy(loading = false, error = "Laden mislukt: ${e.message ?: e.javaClass.simpleName}") }
            }
    }

    companion object {
        const val RADIUS_M = 5_000.0
    }
}
