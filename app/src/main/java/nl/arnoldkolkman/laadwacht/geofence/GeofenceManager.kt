package nl.arnoldkolkman.laadwacht.geofence

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofenceStatusCodes
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import nl.arnoldkolkman.laadwacht.data.db.FavoriteDao
import nl.arnoldkolkman.laadwacht.data.db.FavoriteEntity
import nl.arnoldkolkman.laadwacht.data.diagnostics.DiagnosticsRepository
import nl.arnoldkolkman.laadwacht.domain.Geo
import nl.arnoldkolkman.laadwacht.location.LocationProvider
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Registreert één ENTER-geofence per favoriet. Android staat max. 100 geofences per app toe.
 * Bij meer favorieten kiezen we de 100 die het dichtst bij de laatst bekende positie liggen.
 * De periodieke herregistratie (elke 12 uur) werkt die selectie bij.
 */
@Singleton
class GeofenceManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: FavoriteDao,
    private val diagnostics: DiagnosticsRepository,
    private val locationProvider: LocationProvider,
) {
    private val client = LocationServices.getGeofencingClient(context)
    private val mutex = Mutex()

    private val pendingIntent: PendingIntent by lazy {
        val intent = Intent(context, GeofenceReceiver::class.java).setAction(GeofenceReceiver.ACTION)
        // MUTABLE is verplicht: Play Services vult het event in de extras in.
        PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
    }

    fun hasRequiredPermissions(): Boolean =
        granted(Manifest.permission.ACCESS_FINE_LOCATION) && granted(Manifest.permission.ACCESS_BACKGROUND_LOCATION)

    private fun granted(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED

    /** Haalt alle geofences weg en registreert ze opnieuw op basis van de favorieten. */
    @SuppressLint("MissingPermission")
    suspend fun sync(): String = mutex.withLock {
        val favorites = dao.all()
        if (!hasRequiredPermissions()) {
            return@withLock record("Niet geregistreerd: locatietoestemming 'Altijd toestaan' ontbreekt", 0)
        }
        runCatching { client.removeGeofences(pendingIntent).await() }
        if (favorites.isEmpty()) return@withLock record("Geen favorieten, dus geen geofences", 0)

        val selected = selectWithinLimit(favorites)
        val request = GeofencingRequest.Builder()
            .setInitialTrigger(0) // geen melding bij registratie als je er al bent (bijv. na reboot)
            .addGeofences(selected.map(::toGeofence))
            .build()
        try {
            client.addGeofences(request, pendingIntent).await()
            val suffix = if (selected.size < favorites.size) " (limiet: de ${selected.size} dichtstbijzijnde van ${favorites.size})" else ""
            record("${selected.size} geofence(s) actief$suffix", selected.size)
        } catch (e: ApiException) {
            record("Registreren mislukt: ${GeofenceStatusCodes.getStatusCodeString(e.statusCode)} (${e.statusCode})", 0)
        } catch (e: Exception) {
            record("Registreren mislukt: ${e.message}", 0)
        }
    }

    private suspend fun selectWithinLimit(favorites: List<FavoriteEntity>): List<FavoriteEntity> {
        if (favorites.size <= MAX_GEOFENCES) return favorites
        val me = locationProvider.lastKnown() ?: return favorites.sortedByDescending { it.createdAt }.take(MAX_GEOFENCES)
        return favorites.sortedBy { Geo.distanceMeters(me.latitude, me.longitude, it.latitude, it.longitude) }.take(MAX_GEOFENCES)
    }

    private fun toGeofence(f: FavoriteEntity): Geofence = Geofence.Builder()
        .setRequestId(f.locationId)
        .setCircularRegion(f.latitude, f.longitude, f.radiusMeters.toFloat())
        .setExpirationDuration(Geofence.NEVER_EXPIRE)
        .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER)
        .build()

    private suspend fun record(text: String, count: Int): String {
        diagnostics.registration(text, count)
        return text
    }

    companion object {
        const val MAX_GEOFENCES = 100
    }
}
