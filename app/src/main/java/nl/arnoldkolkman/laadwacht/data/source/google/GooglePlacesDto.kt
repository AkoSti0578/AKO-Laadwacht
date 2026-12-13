package nl.arnoldkolkman.laadwacht.data.source.google

import kotlinx.serialization.Serializable

// Google Places API (New): https://developers.google.com/maps/documentation/places/web-service/reference/rest/v1/places

@Serializable
data class SearchNearbyRequest(
    val includedTypes: List<String> = listOf("electric_vehicle_charging_station"),
    val maxResultCount: Int = 20,
    val rankPreference: String = "DISTANCE",
    val locationRestriction: LocationRestriction,
    val languageCode: String = "nl",
    val regionCode: String = "nl",
)

@Serializable
data class LocationRestriction(val circle: Circle)

@Serializable
data class Circle(val center: LatLngDto, val radius: Double)

@Serializable
data class LatLngDto(val latitude: Double, val longitude: Double)

@Serializable
data class SearchNearbyResponse(val places: List<PlaceDto> = emptyList())

@Serializable
data class PlaceDto(
    /** Place-ID, bijv. "ChIJ…". */
    val id: String,
    val displayName: LocalizedTextDto? = null,
    val formattedAddress: String? = null,
    val shortFormattedAddress: String? = null,
    val location: LatLngDto? = null,
    val evChargeOptions: EvChargeOptionsDto? = null,
)

@Serializable
data class LocalizedTextDto(val text: String? = null, val languageCode: String? = null)

@Serializable
data class EvChargeOptionsDto(
    val connectorCount: Int? = null,
    val connectorAggregation: List<ConnectorAggregationDto> = emptyList(),
)

@Serializable
data class ConnectorAggregationDto(
    /** EV_CONNECTOR_TYPE_TYPE_2, _CCS_COMBO_2, _CHADEMO, _TESLA, … */
    val type: String? = null,
    val maxChargeRateKw: Double? = null,
    val count: Int? = null,
    /** Alleen aanwezig als de exploitant live data aan Google levert. */
    val availableCount: Int? = null,
    val outOfServiceCount: Int? = null,
    val availabilityLastUpdateTime: String? = null,
)
