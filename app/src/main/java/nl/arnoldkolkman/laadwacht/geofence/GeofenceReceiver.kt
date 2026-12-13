package nl.arnoldkolkman.laadwacht.geofence

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofenceStatusCodes
import com.google.android.gms.location.GeofencingEvent
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import nl.arnoldkolkman.laadwacht.data.diagnostics.DiagnosticsRepository
import nl.arnoldkolkman.laadwacht.model.LatLon
import javax.inject.Inject

/** Ontvangt geofence-transities van Play Services en zet de statuscheck in WorkManager. */
@AndroidEntryPoint
class GeofenceReceiver : BroadcastReceiver() {

    @Inject lateinit var diagnostics: DiagnosticsRepository

    override fun onReceive(context: Context, intent: Intent) {
        val event = GeofencingEvent.fromIntent(intent) ?: return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                if (event.hasError()) {
                    val code = event.errorCode
                    diagnostics.geofenceEvent("Fout: ${GeofenceStatusCodes.getStatusCodeString(code)} ($code)")
                    // Na uitzetten van locatievoorzieningen zijn de geofences weg: opnieuw registreren.
                    if (code == GeofenceStatusCodes.GEOFENCE_NOT_AVAILABLE) RegisterGeofencesWorker.enqueueNow(context)
                    return@launch
                }
                if (event.geofenceTransition != Geofence.GEOFENCE_TRANSITION_ENTER) return@launch
                val ids = event.triggeringGeofences.orEmpty().map { it.requestId }
                val loc = event.triggeringLocation?.let { LatLon(it.latitude, it.longitude) }
                diagnostics.geofenceEvent(
                    "ENTER: ${ids.joinToString()}" + (event.triggeringLocation?.let { " (±${it.accuracy.toInt()} m)" } ?: ""),
                )
                ids.forEach { GeofenceCheckWorker.enqueueEnter(context, it, loc) }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION = "nl.arnoldkolkman.laadwacht.GEOFENCE_EVENT"
    }
}
