package nl.arnoldkolkman.laadwacht.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import nl.arnoldkolkman.laadwacht.data.settings.SettingsRepository
import nl.arnoldkolkman.laadwacht.geofence.GeofenceManager
import javax.inject.Inject

@HiltViewModel
class AppViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val geofences: GeofenceManager,
) : ViewModel() {
    /** null = nog aan het laden. */
    val onboardingDone: StateFlow<Boolean?> = settings.settings.map { it.onboardingDone }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        // Permissies kunnen buiten de app om gewijzigd zijn: bij elke start bijwerken.
        resyncGeofences()
    }

    fun finishOnboarding() {
        viewModelScope.launch {
            settings.setOnboardingDone(true)
            geofences.sync()
        }
    }

    /** Na wijziging van permissies opnieuw registreren. */
    fun resyncGeofences() {
        viewModelScope.launch { geofences.sync() }
    }
}
