package nl.arnoldkolkman.laadwacht.data.source.dotnl

import kotlinx.serialization.json.Json
import nl.arnoldkolkman.laadwacht.model.ChargingLocation
import nl.arnoldkolkman.laadwacht.model.ConnectorGroup
import nl.arnoldkolkman.laadwacht.model.ConnectorType
import nl.arnoldkolkman.laadwacht.model.PowerType
import java.time.Instant

object DotNlMapper {

    val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    fun parse(body: String, sourceId: String = DotNlDataSource.ID): List<ChargingLocation> =
        map(json.decodeFromString(FeatureCollectionDto.serializer(), body), sourceId)

    fun map(dto: FeatureCollectionDto, sourceId: String): List<ChargingLocation> =
        dto.features.mapNotNull { map(it, sourceId) }

    fun map(feature: FeatureDto, sourceId: String): ChargingLocation? {
        val coords = feature.geometry?.coordinates ?: return null
        if (coords.size < 2) return null
        val p = feature.properties
        return ChargingLocation(
            id = feature.id,
            latitude = coords[1],
            longitude = coords[0],
            address = p.address?.trim().orEmpty().ifEmpty { feature.id },
            operatorName = p.operatorName ?: p.suboperatorName ?: p.ownerName,
            ownerName = p.ownerName,
            lastUpdated = p.lastUpdated?.let { runCatching { Instant.parse(it) }.getOrNull() },
            groups = p.availabilities.map { a ->
                ConnectorGroup(
                    connectorType = ConnectorType.fromOcpi(a.connectorType),
                    rawConnectorType = a.connectorType,
                    format = a.connectorFormat,
                    powerType = PowerType.fromOcpi(a.powerType),
                    powerMaxKw = (a.powerMax ?: 0.0) / 1000.0,
                    available = a.available,
                    total = a.total,
                )
            },
            sourceId = sourceId,
        )
    }
}
