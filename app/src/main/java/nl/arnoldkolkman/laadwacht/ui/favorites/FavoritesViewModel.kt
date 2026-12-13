package nl.arnoldkolkman.laadwacht.ui.favorites

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.arnoldkolkman.laadwacht.data.ChargingRepository
import nl.arnoldkolkman.laadwacht.data.FavoritesRepository
import nl.arnoldkolkman.laadwacht.data.db.FavoriteEntity
import nl.arnoldkolkman.laadwacht.data.settings.SettingsRepository
import nl.arnoldkolkman.laadwacht.domain.AvailabilityAggregator
import nl.arnoldkolkman.laadwacht.geofence.GeofenceCheckWorker
import nl.arnoldkolkman.laadwacht.model.AvailabilitySummary
import javax.inject.Inject

data class FavoriteRow(val favorite: FavoriteEntity, val summary: AvailabilitySummary?)

data class FavoritesUiState(val rows: List<FavoriteRow> = emptyList(), val loading: Boolean = false)

@HiltViewModel
class FavoritesViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val favorites: FavoritesRepository,
    private val repository: ChargingRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

    private val summaries = MutableStateFlow<Map<String, AvailabilitySummary>>(emptyMap())
    private val loading = MutableStateFlow(false)

    val state: StateFlow<FavoritesUiState> = combine(favorites.favorites, summaries, loading) { favs, sums, l ->
        FavoritesUiState(favs.map { FavoriteRow(it, sums[it.locationId]) }, l)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FavoritesUiState())

    init { refresh() }

    /** Status van alle favorieten ophalen. Achter elkaar, ruim binnen de limiet van 10 requests/s. */
    fun refresh() {
        viewModelScope.launch {
            loading.value = true
            val filter = settings.current().filter
            favorites.favorites.first().forEach { f ->
                repository.location(f.locationId, f.latitude, f.longitude).getOrNull()?.let { loc ->
                    summaries.update { it + (f.locationId to AvailabilityAggregator.summarize(loc, filter)) }
                }
                delay(150)
            }
            loading.value = false
        }
    }

    fun update(f: FavoriteEntity, name: String, radius: Int) = viewModelScope.launch { favorites.update(f, name, radius) }
    fun remove(f: FavoriteEntity) = viewModelScope.launch { favorites.remove(f.locationId) }

    /** Simuleert een geofence-ENTER, zonder cooldown: handig om de melding te testen. */
    fun testNotification(f: FavoriteEntity) = GeofenceCheckWorker.enqueueEnter(context, f.locationId, trigger = null, manual = true)
}
