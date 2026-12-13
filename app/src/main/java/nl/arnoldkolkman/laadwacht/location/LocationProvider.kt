package nl.arnoldkolkman.laadwacht.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import nl.arnoldkolkman.laadwacht.model.LatLon
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocationProvider @Inject constructor(@ApplicationContext private val context: Context) {

    private val client = LocationServices.getFusedLocationProviderClient(context)

    fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Actuele positie (max. [timeoutMs]); valt terug op de laatst bekende. */
    @SuppressLint("MissingPermission")
    suspend fun current(timeoutMs: Long = 15_000, highAccuracy: Boolean = true): LatLon? {
        if (!hasLocationPermission()) return null
        val request = CurrentLocationRequest.Builder()
            .setPriority(if (highAccuracy) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY)
            .setMaxUpdateAgeMillis(60_000)
            .build()
        val loc = runCatching { withTimeoutOrNull(timeoutMs) { client.getCurrentLocation(request, null).await() } }.getOrNull()
            ?: runCatching { client.lastLocation.await() }.getOrNull()
        return loc?.let { LatLon(it.latitude, it.longitude) }
    }

    @SuppressLint("MissingPermission")
    suspend fun lastKnown(): LatLon? {
        if (!hasLocationPermission()) return null
        return runCatching { client.lastLocation.await() }.getOrNull()?.let { LatLon(it.latitude, it.longitude) }
    }

    companion object {
        /** Vaassen, als er (nog) geen locatie is. */
        val FALLBACK = LatLon(52.2858, 5.9667)
    }
}
