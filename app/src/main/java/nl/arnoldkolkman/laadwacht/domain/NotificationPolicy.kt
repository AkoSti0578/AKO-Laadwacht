package nl.arnoldkolkman.laadwacht.domain

import nl.arnoldkolkman.laadwacht.model.AvailabilityStatus
import java.time.Duration
import java.time.Instant

data class NotificationRules(
    val cooldownMinutes: Int = 30,
    val notifyWhenFull: Boolean = false,
    val quietEnabled: Boolean = false,
    val quietStartMinute: Int = 23 * 60,
    val quietEndMinute: Int = 7 * 60,
)

sealed interface NotifyDecision {
    data object Notify : NotifyDecision
    data class Skip(val reason: String) : NotifyDecision
}

/** Pure logica voor anti-spam, stille periode en "ook melden als alles bezet is". */
object NotificationPolicy {

    fun isQuiet(minuteOfDay: Int, rules: NotificationRules): Boolean {
        if (!rules.quietEnabled) return false
        val start = rules.quietStartMinute
        val end = rules.quietEndMinute
        return when {
            start == end -> false
            start < end -> minuteOfDay in start until end
            else -> minuteOfDay >= start || minuteOfDay < end // over middernacht heen
        }
    }

    /** Beslissing bij het binnengaan van een geofence. */
    fun onEnter(
        now: Instant,
        minuteOfDay: Int,
        lastNotifiedAt: Instant?,
        status: AvailabilityStatus,
        rules: NotificationRules,
        ignoreCooldown: Boolean = false,
    ): NotifyDecision {
        if (isQuiet(minuteOfDay, rules)) return NotifyDecision.Skip("stille periode")
        if (!ignoreCooldown && lastNotifiedAt != null &&
            Duration.between(lastNotifiedAt, now) < Duration.ofMinutes(rules.cooldownMinutes.toLong())
        ) return NotifyDecision.Skip("al gemeld binnen ${rules.cooldownMinutes} min")
        if (status != AvailabilityStatus.AVAILABLE && !rules.notifyWhenFull) {
            return NotifyDecision.Skip(if (status == AvailabilityStatus.OCCUPIED) "alles bezet" else "status onbekend")
        }
        return NotifyDecision.Notify
    }

    /** Wijziging die een herhaalcheck meldt: van vrij naar bezet, of van bezet weer naar vrij. */
    enum class Change { BECAME_FULL, BECAME_AVAILABLE, NONE }

    fun onRecheck(
        previousAvailable: Int?,
        currentAvailable: Int,
        currentStatus: AvailabilityStatus,
        minuteOfDay: Int,
        rules: NotificationRules,
    ): Change {
        if (previousAvailable == null || isQuiet(minuteOfDay, rules)) return Change.NONE
        return when {
            previousAvailable > 0 && currentStatus == AvailabilityStatus.OCCUPIED -> Change.BECAME_FULL
            previousAvailable == 0 && currentStatus == AvailabilityStatus.AVAILABLE && currentAvailable > 0 -> Change.BECAME_AVAILABLE
            else -> Change.NONE
        }
    }
}
