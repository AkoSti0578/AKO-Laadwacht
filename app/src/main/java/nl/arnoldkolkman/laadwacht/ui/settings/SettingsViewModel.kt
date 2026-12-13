package nl.arnoldkolkman.laadwacht.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import nl.arnoldkolkman.laadwacht.data.settings.AppSettings
import nl.arnoldkolkman.laadwacht.data.settings.SettingsRepository
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(private val repo: SettingsRepository) : ViewModel() {

    val settings: StateFlow<AppSettings?> = repo.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private fun launch(block: suspend SettingsRepository.() -> Unit) {
        viewModelScope.launch { repo.block() }
    }

    fun setNotifyWhenFull(v: Boolean) = launch { setNotifyWhenFull(v) }
    fun setCooldown(m: Int) = launch { setCooldown(m) }
    fun setQuietEnabled(v: Boolean) = launch { setQuietEnabled(v) }
    fun setQuietStart(m: Int) = launch { setQuietStart(m) }
    fun setQuietEnd(m: Int) = launch { setQuietEnd(m) }
    fun setRecheckEnabled(v: Boolean) = launch { setRecheckEnabled(v) }
    fun setRecheckMinutes(m: Int) = launch { setRecheckMinutes(m) }
    fun setDefaultRadius(m: Int) = launch { setDefaultRadius(m) }
    fun setDataSource(id: String) = launch { setDataSource(id) }
    fun setGoogleApiKey(key: String) = launch { setGoogleApiKey(key) }
    fun setProxy(url: String, key: String) = launch { setProxy(url, key) }
}
