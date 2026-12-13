package nl.arnoldkolkman.laadwacht.domain

import nl.arnoldkolkman.laadwacht.model.AvailabilityStatus
import nl.arnoldkolkman.laadwacht.model.AvailabilitySummary
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

object Format {
    private val NL = Locale.forLanguageTag("nl-NL")

    fun availability(summary: AvailabilitySummary): String = when {
        summary.total <= 0 -> "status onbekend"
        !summary.availabilityKnown && summary.available == 0 -> "${summary.total} punten · status onbekend"
        !summary.availabilityKnown -> "≥ ${summary.available} van ${summary.total} vrij"
        summary.status == AvailabilityStatus.UNKNOWN -> "${summary.available} van ${summary.total} vrij (verouderd)"
        else -> "${summary.available} van ${summary.total} vrij"
    }

    fun power(kw: Double): String = when {
        kw <= 0 -> "? kW"
        kw < 10 -> String.format(NL, "%.1f kW", kw)
        else -> "${kw.roundToInt()} kW"
    }

    fun distance(meters: Double?): String = when {
        meters == null -> ""
        meters < 1000 -> "${(meters / 10).roundToInt() * 10} m"
        else -> String.format(NL, "%.1f km", meters / 1000)
    }

    fun radius(meters: Int): String =
        if (meters < 1000) "$meters m" else String.format(NL, "%.1f km", meters / 1000.0)

    fun relative(instant: Instant?, now: Instant = Instant.now()): String {
        if (instant == null) return "onbekend"
        val d = Duration.between(instant, now)
        return when {
            d.isNegative || d.toMinutes() < 1 -> "zojuist"
            d.toMinutes() < 60 -> "${d.toMinutes()} min geleden"
            d.toHours() < 24 -> "${d.toHours()} uur geleden"
            d.toDays() < 2 -> "gisteren"
            else -> "${d.toDays()} dagen geleden"
        }
    }

    private val dateTime = DateTimeFormatter.ofPattern("d MMM HH:mm:ss", NL)
    fun dateTime(instant: Instant?): String =
        instant?.atZone(ZoneId.systemDefault())?.format(dateTime) ?: "—"

    /** "Laadplein Marktstraat: 2 van 4 vrij · 22 kW · 1,8 km" (zonder naam). */
    fun notificationLine(summary: AvailabilitySummary, distanceMeters: Double?): String =
        listOfNotNull(
            availability(summary),
            power(summary.maxPowerKw),
            distanceMeters?.let { distance(it) },
        ).joinToString(" · ")
}
