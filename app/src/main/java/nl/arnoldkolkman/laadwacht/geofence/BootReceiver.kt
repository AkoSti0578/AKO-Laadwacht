package nl.arnoldkolkman.laadwacht.geofence

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Geofences overleven geen herstart en geen app-update. Hier registreren we ze opnieuw,
 * zonder dat de app geopend hoeft te worden.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> RegisterGeofencesWorker.enqueueNow(context)
        }
    }
}
