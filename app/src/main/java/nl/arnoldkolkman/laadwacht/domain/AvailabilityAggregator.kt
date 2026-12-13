package nl.arnoldkolkman.laadwacht.domain

import nl.arnoldkolkman.laadwacht.model.AvailabilityStatus
import nl.arnoldkolkman.laadwacht.model.AvailabilitySummary
import nl.arnoldkolkman.laadwacht.model.ChargingLocation
import nl.arnoldkolkman.laadwacht.model.ConnectorGroup
import java.time.Duration
import java.time.Instant

object AvailabilityAggregator {

    /** Data ouder dan dit geldt als "onbekend" (grijs). Zie DECISIONS.md. */
    val STALE_AFTER: Duration = Duration.ofDays(7)

    /**
     * Vat een locatie samen. Met [filter] tellen alleen de groepen mee die erdoor komen.
     */
    fun summarize(
        location: ChargingLocation,
        filter: LocationFilter? = null,
        now: Instant = Instant.now(),
    ): AvailabilitySummary {
        val groups = if (filter == null) location.groups else location.groups.filter(filter::matches)
        val merged = mergeMultiConnectorGroups(groups)
        val total = merged.sumOf { it.total.coerceAtLeast(0) }
        val known = merged.filter { it.availabilityKnown }
        val allKnown = known.size == merged.size
        val available = known.sumOf { it.available.coerceIn(0, it.total.coerceAtLeast(0)) }
        val stale = location.lastUpdated == null || location.lastUpdated.isBefore(now.minus(STALE_AFTER))
        val status = when {
            total <= 0 || stale || known.isEmpty() -> AvailabilityStatus.UNKNOWN
            available > 0 -> AvailabilityStatus.AVAILABLE
            // 0 vrij in de bekende groepen, maar van andere groepen weten we het niet
            !allKnown -> AvailabilityStatus.UNKNOWN
            else -> AvailabilityStatus.OCCUPIED
        }
        return AvailabilitySummary(
            available = available,
            total = total,
            status = status,
            maxPowerKw = groups.maxOfOrNull { it.powerMaxKw } ?: 0.0,
            connectorTypes = groups.map { it.connectorType }.toSortedSet(),
            availabilityKnown = allKnown,
        )
    }

    /**
     * Groepen met hetzelfde vermogen en dezelfde tellingen maar een ander connectortype zijn
     * vrijwel zeker dezelfde EVSE's met meerdere kabels (bijv. Tesla CCS 10/12 + T2 10/12).
     * Die tellen we één keer. Groepen van hetzelfde type blijven los.
     */
    fun mergeMultiConnectorGroups(groups: List<ConnectorGroup>): List<ConnectorGroup> =
        groups.groupBy { listOf(it.powerMaxKw, it.available, it.total, it.availabilityKnown) }
            .flatMap { (_, bucket) ->
                val copies = bucket.groupingBy { it.connectorType }.eachCount().values.max()
                bucket.take(copies)
            }
}
