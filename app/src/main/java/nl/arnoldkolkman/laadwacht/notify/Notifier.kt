package nl.arnoldkolkman.laadwacht.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ForegroundInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import nl.arnoldkolkman.laadwacht.MainActivity
import nl.arnoldkolkman.laadwacht.R
import nl.arnoldkolkman.laadwacht.data.db.FavoriteEntity
import nl.arnoldkolkman.laadwacht.domain.Format
import nl.arnoldkolkman.laadwacht.model.AvailabilitySummary
import nl.arnoldkolkman.laadwacht.model.ChargingLocation
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class Notifier @Inject constructor(@ApplicationContext private val context: Context) {

    private val manager = NotificationManagerCompat.from(context)

    fun ensureChannels() {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannels(
            listOf(
                NotificationChannel(CH_APPROACH, "Nadering laadlocatie", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Melding met beschikbaarheid als je een favoriete laadlocatie nadert"
                },
                NotificationChannel(CH_CHANGE, "Statuswijziging", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Een favoriet is ineens vol, of er is weer plek (herhaalcheck)"
                },
                NotificationChannel(CH_BACKGROUND, "Achtergrondcontrole", NotificationManager.IMPORTANCE_MIN).apply {
                    description = "Kort zichtbaar terwijl de status wordt opgehaald (alleen Android 10/11)"
                },
            ),
        )
    }

    fun canNotify(): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return manager.areNotificationsEnabled()
    }

    /** "Laadplein Marktstraat: 2 van 4 vrij · 22 kW · 1,8 km", met Navigeer-knop. Geeft de tekst terug. */
    fun showApproach(
        favorite: FavoriteEntity,
        location: ChargingLocation?,
        summary: AvailabilitySummary?,
        distanceMeters: Double?,
    ): String {
        val line = if (summary != null) Format.notificationLine(summary, distanceMeters)
        else listOfNotNull("status kon niet worden opgehaald", distanceMeters?.let(Format::distance)).joinToString(" · ")
        post(CH_APPROACH, favorite, title = favorite.name, text = line, updated = location?.lastUpdated)
        return "${favorite.name}: $line"
    }

    fun showChange(
        favorite: FavoriteEntity,
        location: ChargingLocation,
        summary: AvailabilitySummary,
        distanceMeters: Double?,
        becameFull: Boolean,
    ): String {
        val title = if (becameFull) "${favorite.name}: nu alles bezet" else "${favorite.name}: er is weer plek"
        val line = Format.notificationLine(summary, distanceMeters)
        post(CH_CHANGE, favorite, title = title, text = line, updated = location.lastUpdated)
        return "$title · $line"
    }

    private fun post(channel: String, favorite: FavoriteEntity, title: String, text: String, updated: Instant?) {
        if (!canNotify()) return
        val id = notificationId(favorite.locationId)

        val open = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(MainActivity.EXTRA_LOCATION_ID, favorite.locationId)
            .putExtra(MainActivity.EXTRA_LAT, favorite.latitude)
            .putExtra(MainActivity.EXTRA_LON, favorite.longitude)
        val openPi = PendingIntent.getActivity(context, id, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val nav = NavigationIntents.create(context, favorite.latitude, favorite.longitude, favorite.name)
        val navPi = PendingIntent.getActivity(context, id + 1, nav, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val big = buildString {
            append(text)
            append("\n").append(favorite.address)
            updated?.let { append(" · bijgewerkt ").append(Format.relative(it)) }
        }
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_laadwacht)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(big))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .setContentIntent(openPi)
            .setAutoCancel(true)
            .addAction(R.drawable.ic_navigate, "Navigeer", navPi)
            .build()
        @Suppress("MissingPermission")
        manager.notify(id, notification)
    }

    /** Vereist voor expedited work op Android 10/11 (draait daar als foreground service). */
    fun foregroundInfo(): ForegroundInfo {
        val n = NotificationCompat.Builder(context, CH_BACKGROUND)
            .setSmallIcon(R.drawable.ic_stat_laadwacht)
            .setContentTitle("Laadstatus ophalen…")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .build()
        return ForegroundInfo(FOREGROUND_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    }

    private fun notificationId(locationId: String) = (locationId.hashCode() and 0x3FFFFFFF) * 2

    companion object {
        const val CH_APPROACH = "approach"
        const val CH_CHANGE = "status_change"
        const val CH_BACKGROUND = "background"
        private const val FOREGROUND_ID = 1
    }
}
