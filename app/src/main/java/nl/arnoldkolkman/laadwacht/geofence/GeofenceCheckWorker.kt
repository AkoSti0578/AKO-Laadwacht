package nl.arnoldkolkman.laadwacht.geofence

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import nl.arnoldkolkman.laadwacht.data.ChargingRepository
import nl.arnoldkolkman.laadwacht.data.db.FavoriteDao
import nl.arnoldkolkman.laadwacht.data.db.NotifyStateDao
import nl.arnoldkolkman.laadwacht.data.db.NotifyStateEntity
import nl.arnoldkolkman.laadwacht.data.diagnostics.DiagnosticsRepository
import nl.arnoldkolkman.laadwacht.data.settings.SettingsRepository
import nl.arnoldkolkman.laadwacht.domain.AvailabilityAggregator
import nl.arnoldkolkman.laadwacht.domain.Geo
import nl.arnoldkolkman.laadwacht.domain.NotificationPolicy
import nl.arnoldkolkman.laadwacht.domain.NotifyDecision
import nl.arnoldkolkman.laadwacht.location.LocationProvider
import nl.arnoldkolkman.laadwacht.model.AvailabilityStatus
import nl.arnoldkolkman.laadwacht.model.LatLon
import nl.arnoldkolkman.laadwacht.notify.Notifier
import java.time.Instant
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/**
 * Haalt na een geofence-ENTER direct de actuele status op en meldt die (met anti-spam).
 * Plant daarna, als dat aanstaat, herhaalchecks zolang je binnen de straal bent.
 */
@HiltWorker
class GeofenceCheckWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val favorites: FavoriteDao,
    private val notifyState: NotifyStateDao,
    private val repository: ChargingRepository,
    private val settings: SettingsRepository,
    private val locationProvider: LocationProvider,
    private val notifier: Notifier,
    private val diagnostics: DiagnosticsRepository,
) : CoroutineWorker(context, params) {

    override suspend fun getForegroundInfo(): ForegroundInfo = notifier.foregroundInfo()

    override suspend fun doWork(): Result {
        val id = inputData.getString(KEY_ID) ?: return Result.failure()
        val mode = inputData.getString(KEY_MODE) ?: MODE_ENTER
        val fav = favorites.get(id) ?: return Result.success() // inmiddels verwijderd
        val s = settings.current()
        val rules = s.notificationRules
        val now = Instant.now()
        val minuteOfDay = LocalTime.now().let { it.hour * 60 + it.minute }

        val here: LatLon? = when (mode) {
            MODE_RECHECK -> locationProvider.current(timeoutMs = 20_000, highAccuracy = false)
            else -> triggerLocation() ?: locationProvider.lastKnown()
        }
        val distance = here?.let { Geo.distanceMeters(it.latitude, it.longitude, fav.latitude, fav.longitude) }

        if (mode == MODE_RECHECK && (distance == null || distance > fav.radiusMeters * 1.2)) {
            diagnostics.geofenceEvent("Herhaalcheck ${fav.name}: niet meer binnen de straal, gestopt")
            return Result.success()
        }

        val result = repository.location(fav.locationId, fav.latitude, fav.longitude)
        if (result.isFailure && runAttemptCount < MAX_RETRIES) return Result.retry()
        val location = result.getOrNull()
        val summary = location?.let { AvailabilityAggregator.summarize(it, s.filter, now) }
        val previous = notifyState.get(id) ?: NotifyStateEntity(id)

        when (mode) {
            MODE_ENTER, MODE_MANUAL -> {
                val decision = NotificationPolicy.onEnter(
                    now = now,
                    minuteOfDay = minuteOfDay,
                    lastNotifiedAt = previous.lastNotifiedAt?.let(Instant::ofEpochMilli),
                    status = summary?.status ?: AvailabilityStatus.UNKNOWN,
                    rules = rules,
                    ignoreCooldown = mode == MODE_MANUAL,
                )
                if (decision is NotifyDecision.Notify) {
                    val text = notifier.showApproach(fav, location, summary, distance)
                    diagnostics.notification(if (notifier.canNotify()) text else "Niet getoond (notificaties uit): $text")
                    notifyState.upsert(previous.copy(lastNotifiedAt = now.toEpochMilli(), lastAvailable = summary?.available, lastCheckedAt = now.toEpochMilli()))
                } else {
                    val reason = (decision as NotifyDecision.Skip).reason
                    diagnostics.geofenceEvent("${fav.name}: geen melding ($reason)")
                    notifyState.upsert(previous.copy(lastAvailable = summary?.available ?: previous.lastAvailable, lastCheckedAt = now.toEpochMilli()))
                }
                if (mode == MODE_ENTER && s.recheckEnabled && summary != null && !NotificationPolicy.isQuiet(minuteOfDay, rules)) {
                    scheduleRecheck(applicationContext, id, s.recheckMinutes, round = 1)
                }
            }
            MODE_RECHECK -> {
                val round = inputData.getInt(KEY_ROUND, 1)
                if (summary != null && location != null) {
                    val change = NotificationPolicy.onRecheck(previous.lastAvailable, summary.available, summary.status, minuteOfDay, rules)
                    if (change != NotificationPolicy.Change.NONE) {
                        val text = notifier.showChange(fav, location, summary, distance, becameFull = change == NotificationPolicy.Change.BECAME_FULL)
                        diagnostics.notification(text)
                        notifyState.upsert(previous.copy(lastNotifiedAt = now.toEpochMilli(), lastAvailable = summary.available, lastCheckedAt = now.toEpochMilli()))
                    } else {
                        notifyState.upsert(previous.copy(lastAvailable = summary.available, lastCheckedAt = now.toEpochMilli()))
                    }
                }
                if (s.recheckEnabled && round < MAX_RECHECK_ROUNDS) {
                    scheduleRecheck(applicationContext, id, s.recheckMinutes, round + 1)
                }
            }
        }
        return Result.success()
    }

    private fun triggerLocation(): LatLon? {
        if (!inputData.keyValueMap.containsKey(KEY_LAT)) return null
        return LatLon(inputData.getDouble(KEY_LAT, 0.0), inputData.getDouble(KEY_LON, 0.0))
    }

    companion object {
        private const val KEY_ID = "id"
        private const val KEY_MODE = "mode"
        private const val KEY_LAT = "lat"
        private const val KEY_LON = "lon"
        private const val KEY_ROUND = "round"
        const val MODE_ENTER = "enter"
        const val MODE_MANUAL = "manual"
        const val MODE_RECHECK = "recheck"
        private const val MAX_RETRIES = 3
        /** Max. aantal herhaalchecks per binnenkomst (bij 5 min ≈ 1 uur). */
        const val MAX_RECHECK_ROUNDS = 12

        private val network = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun enqueueEnter(context: Context, id: String, trigger: LatLon?, manual: Boolean = false) {
            val data = buildMap<String, Any> {
                put(KEY_ID, id)
                put(KEY_MODE, if (manual) MODE_MANUAL else MODE_ENTER)
                trigger?.let { put(KEY_LAT, it.latitude); put(KEY_LON, it.longitude) }
            }
            val request = OneTimeWorkRequestBuilder<GeofenceCheckWorker>()
                .setInputData(workDataOf(*data.toList().toTypedArray()))
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .setConstraints(network)
                .setBackoffCriteria(BackoffPolicy.LINEAR, 20, TimeUnit.SECONDS)
                .build()
            val wm = WorkManager.getInstance(context)
            wm.cancelUniqueWork("recheck-$id")
            wm.enqueueUniqueWork("enter-$id", if (manual) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP, request)
        }

        fun scheduleRecheck(context: Context, id: String, minutes: Int, round: Int) {
            val request = OneTimeWorkRequestBuilder<GeofenceCheckWorker>()
                .setInputData(workDataOf(KEY_ID to id, KEY_MODE to MODE_RECHECK, KEY_ROUND to round))
                .setInitialDelay(minutes.toLong().coerceAtLeast(1), TimeUnit.MINUTES)
                .setConstraints(network)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork("recheck-$id", ExistingWorkPolicy.REPLACE, request)
        }
    }
}
