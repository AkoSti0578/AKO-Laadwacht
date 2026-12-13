package nl.arnoldkolkman.laadwacht.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.arnoldkolkman.laadwacht.data.ChargingRepository
import nl.arnoldkolkman.laadwacht.data.FavoritesRepository
import nl.arnoldkolkman.laadwacht.data.db.FavoriteEntity
import nl.arnoldkolkman.laadwacht.data.settings.SettingsRepository
import nl.arnoldkolkman.laadwacht.domain.LocationFilter
import nl.arnoldkolkman.laadwacht.location.LocationProvider
import nl.arnoldkolkman.laadwacht.model.ChargingLocation
import nl.arnoldkolkman.laadwacht.model.LatLon
import javax.inject.Inject

data class DetailUiState(
    val id: String,
    val location: ChargingLocation? = null,
    val myLocation: LatLon? = null,
    val filter: LocationFilter = LocationFilter(),
    val loading: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class DetailViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repository: ChargingRepository,
    private val settings: SettingsRepository,
    private val locationProvider: LocationProvider,
    private val favorites: FavoritesRepository,
) : ViewModel() {

    val id: String = checkNotNull(savedState["id"])
    private val lat: Double = savedState.get<String>("lat")?.toDoubleOrNull() ?: 0.0
    private val lon: Double = savedState.get<String>("lon")?.toDoubleOrNull() ?: 0.0

    private val _state = MutableStateFlow(DetailUiState(id = id, location = repository.cached(id)))
    val state: StateFlow<DetailUiState> = _state.asStateFlow()

    val favorite: StateFlow<FavoriteEntity?> = favorites.observe(id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    suspend fun defaultRadius(): Int = settings.current().defaultRadiusMeters

    fun saveFavorite(name: String, radius: Int) {
        val loc = _state.value.location ?: return
        viewModelScope.launch { favorites.save(loc, name, radius) }
    }

    fun removeFavorite() {
        viewModelScope.launch { favorites.remove(id) }
    }

    init {
        viewModelScope.launch {
            _state.update { it.copy(filter = settings.current().filter, myLocation = locationProvider.lastKnown()) }
        }
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            val known = _state.value.location
            repository.location(id, known?.latitude ?: lat, known?.longitude ?: lon)
                .onSuccess { loc ->
                    _state.update {
                        it.copy(
                            location = loc ?: it.location,
                            loading = false,
                            error = if (loc == null) "Locatie niet (meer) gevonden bij de bron" else null,
                        )
                    }
                }
                .onFailure { e -> _state.update { it.copy(loading = false, error = "Vernieuwen mislukt: ${e.message}") } }
        }
    }
}
