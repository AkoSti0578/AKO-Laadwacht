package nl.arnoldkolkman.laadwacht.data.source.google

import kotlinx.serialization.json.Json
import nl.arnoldkolkman.laadwacht.model.ChargingLocation
import nl.arnoldkolkman.laadwacht.model.ConnectorGroup
import nl.arnoldkolkman.laadwacht.model.ConnectorType
import nl.arnoldkolkman.laadwacht.model.PowerType
import java.time.Instant

object GooglePlacesMapper {

    val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
        encodeDefaults = true
    }

    const val ID_PREFIX = "google:"

    fun connectorType(type: String?): ConnectorType = when (type) {
        "EV_CONNECTOR_TYPE_TYPE_2" -> ConnectorType.TYPE2
        "EV_CONNECTOR_TYPE_CCS_COMBO_2", "EV_CONNECTOR_TYPE_CCS_COMBO_1" -> ConnectorType.CCS
        "EV_CONNECTOR_TYPE_CHADEMO" -> ConnectorType.CHADEMO
        else -> ConnectorType.OTHER
    }

    private fun powerType(type: String?, kw: Double): PowerType = when (type) {
        "EV_CONNECTOR_TYPE_CCS_COMBO_2", "EV_CONNECTOR_TYPE_CCS_COMBO_1", "EV_CONNECTOR_TYPE_CHADEMO",
        "EV_CONNECTOR_TYPE_TESLA", "EV_CONNECTOR_TYPE_NACS",
        -> PowerType.DC
        "EV_CONNECTOR_TYPE_TYPE_2" -> if (kw > 43) PowerType.DC else PowerType.AC3
        else -> PowerType.UNKNOWN
    }

    /**
     * @param fetchedAt gebruikt als "laatst bijgewerkt" wanneer Google wel live tellingen maar geen tijdstip geeft.
     * Zonder evChargeOptions (geen connectorinformatie) slaan we de plek over: dan valt er niets te tonen.
     */
    fun map(place: PlaceDto, fetchedAt: Instant = Instant.now()): ChargingLocation? {
        val loc = place.location ?: return null
        val aggregations = place.evChargeOptions?.connectorAggregation.orEmpty()
        val groups = aggregations.map { a ->
            val kw = a.maxChargeRateKw ?: 0.0
            ConnectorGroup(
                connectorType = connectorType(a.type),
                rawConnectorType = a.type?.removePrefix("EV_CONNECTOR_TYPE_"),
                format = null,
                powerType = powerType(a.type, kw),
                powerMaxKw = kw,
                available = a.availableCount ?: 0,
                total = a.count ?: 0,
                availabilityKnown = a.availableCount != null,
            )
        }
        if (groups.isEmpty()) return null
        val updated = aggregations.mapNotNull { it.availabilityLastUpdateTime }
            .mapNotNull { runCatching { Instant.parse(it) }.getOrNull() }
            .maxOrNull()
            ?: fetchedAt.takeIf { groups.any { it.availabilityKnown } }
            ?: fetchedAt // statische info is actueel; status zelf blijft "onbekend"
        val name = place.displayName?.text
        return ChargingLocation(
            id = ID_PREFIX + place.id,
            latitude = loc.latitude,
            longitude = loc.longitude,
            address = place.shortFormattedAddress ?: place.formattedAddress ?: name ?: place.id,
            operatorName = name,
            ownerName = null,
            lastUpdated = updated,
            groups = groups,
            sourceId = GooglePlacesDataSource.ID,
        )
    }

    fun parseSearch(body: String): List<ChargingLocation> =
        json.decodeFromString(SearchNearbyResponse.serializer(), body).places.mapNotNull { map(it) }
}
