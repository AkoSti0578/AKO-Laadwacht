package nl.arnoldkolkman.laadwacht.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import nl.arnoldkolkman.laadwacht.domain.LocationFilter
import nl.arnoldkolkman.laadwacht.domain.NotificationRules
import nl.arnoldkolkman.laadwacht.model.ConnectorType
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

data class AppSettings(
    val filter: LocationFilter = LocationFilter(),
    val defaultRadiusMeters: Int = 2000,
    val notifyWhenFull: Boolean = false,
    val cooldownMinutes: Int = 30,
    val quietEnabled: Boolean = false,
    /** Minuten na middernacht. */
    val quietStartMinute: Int = 23 * 60,
    val quietEndMinute: Int = 7 * 60,
    val recheckEnabled: Boolean = true,
    val recheckMinutes: Int = 5,
    val dataSourceId: String = "dotnl",
    val proxyUrl: String = "",
    val apiKey: String = "",
    val googleApiKey: String = "",
    val onboardingDone: Boolean = false,
) {
    val notificationRules: NotificationRules
        get() = NotificationRules(
            cooldownMinutes = cooldownMinutes,
            notifyWhenFull = notifyWhenFull,
            quietEnabled = quietEnabled,
            quietStartMinute = quietStartMinute,
            quietEndMinute = quietEndMinute,
        )
}

@Singleton
class SettingsRepository @Inject constructor(@ApplicationContext context: Context) {

    private val store = context.settingsStore

    private object K {
        val connectorTypes = stringSetPreferencesKey("connector_types")
        val minPower = doublePreferencesKey("min_power_kw")
        val onlyAvailable = booleanPreferencesKey("only_available")
        val defaultRadius = intPreferencesKey("default_radius_m")
        val notifyWhenFull = booleanPreferencesKey("notify_when_full")
        val cooldown = intPreferencesKey("cooldown_min")
        val quietEnabled = booleanPreferencesKey("quiet_enabled")
        val quietStart = intPreferencesKey("quiet_start")
        val quietEnd = intPreferencesKey("quiet_end")
        val recheckEnabled = booleanPreferencesKey("recheck_enabled")
        val recheckMinutes = intPreferencesKey("recheck_minutes")
        val dataSource = stringPreferencesKey("data_source")
        val proxyUrl = stringPreferencesKey("proxy_url")
        val apiKey = stringPreferencesKey("api_key")
        val googleApiKey = stringPreferencesKey("google_api_key")
        val onboardingDone = booleanPreferencesKey("onboarding_done")
    }

    val settings: Flow<AppSettings> = store.data.map { p ->
        val d = AppSettings()
        AppSettings(
            filter = LocationFilter(
                connectorTypes = p[K.connectorTypes]
                    ?.mapNotNull { n -> ConnectorType.entries.firstOrNull { it.name == n } }?.toSet()
                    ?: d.filter.connectorTypes,
                minPowerKw = p[K.minPower] ?: d.filter.minPowerKw,
                onlyAvailable = p[K.onlyAvailable] ?: d.filter.onlyAvailable,
            ),
            defaultRadiusMeters = p[K.defaultRadius] ?: d.defaultRadiusMeters,
            notifyWhenFull = p[K.notifyWhenFull] ?: d.notifyWhenFull,
            cooldownMinutes = p[K.cooldown] ?: d.cooldownMinutes,
            quietEnabled = p[K.quietEnabled] ?: d.quietEnabled,
            quietStartMinute = p[K.quietStart] ?: d.quietStartMinute,
            quietEndMinute = p[K.quietEnd] ?: d.quietEndMinute,
            recheckEnabled = p[K.recheckEnabled] ?: d.recheckEnabled,
            recheckMinutes = p[K.recheckMinutes] ?: d.recheckMinutes,
            dataSourceId = p[K.dataSource] ?: d.dataSourceId,
            proxyUrl = p[K.proxyUrl] ?: d.proxyUrl,
            apiKey = p[K.apiKey] ?: d.apiKey,
            googleApiKey = p[K.googleApiKey] ?: d.googleApiKey,
            onboardingDone = p[K.onboardingDone] ?: d.onboardingDone,
        )
    }

    suspend fun current(): AppSettings = settings.first()

    suspend fun setFilter(filter: LocationFilter) = store.edit {
        it[K.connectorTypes] = filter.connectorTypes.map(ConnectorType::name).toSet()
        it[K.minPower] = filter.minPowerKw
        it[K.onlyAvailable] = filter.onlyAvailable
    }

    suspend fun setDefaultRadius(m: Int) = store.edit { it[K.defaultRadius] = m }
    suspend fun setNotifyWhenFull(v: Boolean) = store.edit { it[K.notifyWhenFull] = v }
    suspend fun setCooldown(min: Int) = store.edit { it[K.cooldown] = min }
    suspend fun setQuietEnabled(v: Boolean) = store.edit { it[K.quietEnabled] = v }
    suspend fun setQuietStart(minute: Int) = store.edit { it[K.quietStart] = minute }
    suspend fun setQuietEnd(minute: Int) = store.edit { it[K.quietEnd] = minute }
    suspend fun setRecheckEnabled(v: Boolean) = store.edit { it[K.recheckEnabled] = v }
    suspend fun setRecheckMinutes(min: Int) = store.edit { it[K.recheckMinutes] = min }
    suspend fun setDataSource(id: String) = store.edit { it[K.dataSource] = id }
    suspend fun setProxy(url: String, apiKey: String) = store.edit {
        it[K.proxyUrl] = url.trim()
        it[K.apiKey] = apiKey.trim()
    }
    suspend fun setGoogleApiKey(key: String) = store.edit { it[K.googleApiKey] = key.trim() }
    suspend fun setOnboardingDone(v: Boolean) = store.edit { it[K.onboardingDone] = v }
}
