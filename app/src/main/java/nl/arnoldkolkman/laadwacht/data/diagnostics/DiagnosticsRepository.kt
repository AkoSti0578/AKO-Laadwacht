package nl.arnoldkolkman.laadwacht.data.diagnostics

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

private val Context.diagStore: DataStore<Preferences> by preferencesDataStore(name = "diagnostics")

data class DiagEntry(val at: Instant, val text: String)

data class Diagnostics(
    val lastApiCall: DiagEntry? = null,
    val lastSecondaryApiCall: DiagEntry? = null,
    val lastGeofenceEvent: DiagEntry? = null,
    val lastRegistration: DiagEntry? = null,
    val lastNotification: DiagEntry? = null,
    val registeredGeofences: Int = 0,
)

/** Gegevens voor de statuspagina. */
@Singleton
class DiagnosticsRepository @Inject constructor(@ApplicationContext context: Context) {
    private val store = context.diagStore

    private fun keys(name: String) = longPreferencesKey("${name}_at") to stringPreferencesKey("${name}_text")
    private val api = keys("api")
    private val secondary = keys("api_secondary")
    private val geofence = keys("geofence")
    private val registration = keys("registration")
    private val notification = keys("notification")
    private val count = intPreferencesKey("registered_count")

    val diagnostics: Flow<Diagnostics> = store.data.map { p ->
        fun entry(k: Pair<Preferences.Key<Long>, Preferences.Key<String>>) =
            p[k.first]?.let { DiagEntry(Instant.ofEpochMilli(it), p[k.second].orEmpty()) }
        Diagnostics(
            lastApiCall = entry(api),
            lastSecondaryApiCall = entry(secondary),
            lastGeofenceEvent = entry(geofence),
            lastRegistration = entry(registration),
            lastNotification = entry(notification),
            registeredGeofences = p[count] ?: 0,
        )
    }

    private suspend fun put(k: Pair<Preferences.Key<Long>, Preferences.Key<String>>, text: String) {
        store.edit {
            it[k.first] = System.currentTimeMillis()
            it[k.second] = text
        }
    }

    suspend fun apiCall(text: String) = put(api, text)
    suspend fun secondaryApiCall(text: String) = put(secondary, text)
    suspend fun geofenceEvent(text: String) = put(geofence, text)
    suspend fun notification(text: String) = put(notification, text)
    suspend fun registration(text: String, registered: Int) {
        put(registration, text)
        store.edit { it[count] = registered }
    }
}
