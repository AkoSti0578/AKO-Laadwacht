package nl.arnoldkolkman.laadwacht.geofence

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

@HiltWorker
class RegisterGeofencesWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val geofences: GeofenceManager,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        geofences.sync()
        return Result.success()
    }

    companion object {
        fun enqueueNow(context: Context) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                "geofence-sync",
                ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<RegisterGeofencesWorker>().build(),
            )
        }

        /** Vangnet: elke 12 uur opnieuw registreren (bijv. na wissen van Play-services-data). */
        fun schedulePeriodic(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "geofence-periodic",
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<RegisterGeofencesWorker>(12, TimeUnit.HOURS).build(),
            )
        }
    }
}
