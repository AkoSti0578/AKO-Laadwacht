package nl.arnoldkolkman.laadwacht.domain

import nl.arnoldkolkman.laadwacht.model.AvailabilityStatus
import nl.arnoldkolkman.laadwacht.model.AvailabilitySummary
import nl.arnoldkolkman.laadwacht.model.ChargingLocation
import nl.arnoldkolkman.laadwacht.model.ConnectorGroup
import nl.arnoldkolkman.laadwacht.model.ConnectorType
import nl.arnoldkolkman.laadwacht.model.LatLon
import java.time.Instant

data class LocationFilter(
    /** Leeg = alle typen. */
    val connectorTypes: Set<ConnectorType> = DEFAULT_TYPES,
    val minPowerKw: Double = 0.0,
    val onlyAvailable: Boolean = false,
) {
    fun matches(group: ConnectorGroup): Boolean =
        (connectorTypes.isEmpty() || group.connectorType in connectorTypes) && group.powerMaxKw >= minPowerKw

    companion object {
        val DEFAULT_TYPES = setOf(ConnectorType.TYPE2, ConnectorType.CCS)
    }
}

data class LocationItem(
    val location: ChargingLocation,
    val summary: AvailabilitySummary,
    val distanceMeters: Double?,
)

object LocationListBuilder {
    /** Filtert, vat samen en sorteert op afstand tot [origin] (dichtstbijzijnde eerst). */
    fun build(
        locations: List<ChargingLocation>,
        filter: LocationFilter,
        origin: LatLon?,
        now: Instant = Instant.now(),
    ): List<LocationItem> = locations
        .filter { loc -> loc.groups.any(filter::matches) }
        .map { loc ->
            LocationItem(
                location = loc,
                summary = AvailabilityAggregator.summarize(loc, filter, now),
                distanceMeters = origin?.let { Geo.distanceMeters(it.latitude, it.longitude, loc.latitude, loc.longitude) },
            )
        }
        .filter { !filter.onlyAvailable || it.summary.status == AvailabilityStatus.AVAILABLE }
        .sortedWith(compareBy(nullsLast()) { it.distanceMeters })
}
