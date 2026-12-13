package nl.arnoldkolkman.laadwacht

import nl.arnoldkolkman.laadwacht.domain.NotificationPolicy
import nl.arnoldkolkman.laadwacht.domain.NotificationPolicy.Change
import nl.arnoldkolkman.laadwacht.domain.NotificationRules
import nl.arnoldkolkman.laadwacht.domain.NotifyDecision
import nl.arnoldkolkman.laadwacht.model.AvailabilityStatus.AVAILABLE
import nl.arnoldkolkman.laadwacht.model.AvailabilityStatus.OCCUPIED
import nl.arnoldkolkman.laadwacht.model.AvailabilityStatus.UNKNOWN
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class NotificationPolicyTest {

    private val now = Instant.parse("2026-12-13T12:00:00Z")
    private val noon = 12 * 60
    private val rules = NotificationRules(cooldownMinutes = 30)

    private fun minutesAgo(m: Long) = now.minusSeconds(m * 60)

    @Test
    fun firstEnterNotifies() {
        assertEquals(NotifyDecision.Notify, NotificationPolicy.onEnter(now, noon, null, AVAILABLE, rules))
    }

    @Test
    fun secondEnterWithinCooldownIsSuppressed() {
        assertTrue(NotificationPolicy.onEnter(now, noon, minutesAgo(10), AVAILABLE, rules) is NotifyDecision.Skip)
        assertTrue(NotificationPolicy.onEnter(now, noon, minutesAgo(29), AVAILABLE, rules) is NotifyDecision.Skip)
    }

    @Test
    fun enterAfterCooldownNotifiesAgain() {
        assertEquals(NotifyDecision.Notify, NotificationPolicy.onEnter(now, noon, minutesAgo(30), AVAILABLE, rules))
        assertEquals(NotifyDecision.Notify, NotificationPolicy.onEnter(now, noon, minutesAgo(90), AVAILABLE, rules))
    }

    @Test
    fun cooldownIsConfigurable() {
        val r = rules.copy(cooldownMinutes = 120)
        assertTrue(NotificationPolicy.onEnter(now, noon, minutesAgo(90), AVAILABLE, r) is NotifyDecision.Skip)
    }

    @Test
    fun manualCheckIgnoresCooldown() {
        assertEquals(
            NotifyDecision.Notify,
            NotificationPolicy.onEnter(now, noon, minutesAgo(1), AVAILABLE, rules, ignoreCooldown = true),
        )
    }

    @Test
    fun fullOnlyNotifiesWhenEnabled() {
        assertTrue(NotificationPolicy.onEnter(now, noon, null, OCCUPIED, rules) is NotifyDecision.Skip)
        assertTrue(NotificationPolicy.onEnter(now, noon, null, UNKNOWN, rules) is NotifyDecision.Skip)
        val r = rules.copy(notifyWhenFull = true)
        assertEquals(NotifyDecision.Notify, NotificationPolicy.onEnter(now, noon, null, OCCUPIED, r))
    }

    @Test
    fun quietPeriodAcrossMidnight() {
        val r = rules.copy(quietEnabled = true, quietStartMinute = 23 * 60, quietEndMinute = 7 * 60)
        assertTrue(NotificationPolicy.isQuiet(23 * 60, r))
        assertTrue(NotificationPolicy.isQuiet(2 * 60, r))
        assertTrue(NotificationPolicy.isQuiet(7 * 60 - 1, r))
        assertFalse(NotificationPolicy.isQuiet(7 * 60, r))
        assertFalse(NotificationPolicy.isQuiet(noon, r))
        assertTrue(NotificationPolicy.onEnter(now, 30, null, AVAILABLE, r) is NotifyDecision.Skip)
        assertFalse(NotificationPolicy.isQuiet(2 * 60, r.copy(quietEnabled = false)))
    }

    @Test
    fun quietPeriodSameDay() {
        val r = rules.copy(quietEnabled = true, quietStartMinute = 9 * 60, quietEndMinute = 17 * 60)
        assertTrue(NotificationPolicy.isQuiet(noon, r))
        assertFalse(NotificationPolicy.isQuiet(18 * 60, r))
    }

    @Test
    fun recheckDetectsChanges() {
        assertEquals(Change.BECAME_FULL, NotificationPolicy.onRecheck(2, 0, OCCUPIED, noon, rules))
        assertEquals(Change.BECAME_AVAILABLE, NotificationPolicy.onRecheck(0, 1, AVAILABLE, noon, rules))
        assertEquals(Change.NONE, NotificationPolicy.onRecheck(2, 1, AVAILABLE, noon, rules))
        assertEquals(Change.NONE, NotificationPolicy.onRecheck(0, 0, OCCUPIED, noon, rules))
        assertEquals(Change.NONE, NotificationPolicy.onRecheck(null, 0, OCCUPIED, noon, rules))
        assertEquals(Change.NONE, NotificationPolicy.onRecheck(2, 0, UNKNOWN, noon, rules))
        val quiet = rules.copy(quietEnabled = true, quietStartMinute = 0, quietEndMinute = 23 * 60)
        assertEquals(Change.NONE, NotificationPolicy.onRecheck(2, 0, OCCUPIED, noon, quiet))
    }
}
