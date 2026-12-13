package nl.arnoldkolkman.laadwacht.data.source.dotnl

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// Gebaseerd op de werkelijke response, zie docs/API.md en docs/sample-response.json.

@Serializable
data class FeatureCollectionDto(
    val type: String? = null,
    val features: List<FeatureDto> = emptyList(),
)

@Serializable
data class FeatureDto(
    val id: String,
    val geometry: GeometryDto? = null,
    val properties: PropertiesDto = PropertiesDto(),
)

@Serializable
data class GeometryDto(
    val type: String? = null,
    /** GeoJSON-volgorde: [lon, lat]. */
    val coordinates: List<Double> = emptyList(),
)

@Serializable
data class PropertiesDto(
    val address: String? = null,
    @SerialName("last_updated") val lastUpdated: String? = null,
    @SerialName("cpo_id") val cpoId: String? = null,
    val availabilities: List<AvailabilityDto> = emptyList(),
    val country: String? = null,
    @SerialName("operator_name") val operatorName: String? = null,
    @SerialName("owner_name") val ownerName: String? = null,
    @SerialName("suboperator_name") val suboperatorName: String? = null,
)

@Serializable
data class AvailabilityDto(
    val available: Int = 0,
    val total: Int = 0,
    @SerialName("connector_type") val connectorType: String? = null,
    @SerialName("connector_format") val connectorFormat: String? = null,
    /** Watt. */
    @SerialName("power_max") val powerMax: Double? = null,
    @SerialName("power_type") val powerType: String? = null,
    @SerialName("tariff_ids") val tariffIds: List<String> = emptyList(),
)
