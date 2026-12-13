package nl.arnoldkolkman.laadwacht.data.source.dotnl

import nl.arnoldkolkman.laadwacht.data.source.ChargingDataSource
import nl.arnoldkolkman.laadwacht.domain.Geo
import nl.arnoldkolkman.laadwacht.model.BoundingBox
import nl.arnoldkolkman.laadwacht.model.ChargingLocation
import java.util.Locale

/**
 * DOT-NL GeoJSON-API. Wordt ook gebruikt voor een eigen proxy die hetzelfde formaat serveert
 * (andere [api]-instantie met eigen base-URL en eventuele key-header).
 */
class DotNlDataSource(
    private val api: DotNlApi,
    override val id: String = ID,
    override val displayName: String = "DOT-NL (NDW)",
) : ChargingDataSource {

    override suspend fun locationsIn(bbox: BoundingBox): List<ChargingLocation> {
        require(bbox.areaDeg2 <= Geo.MAX_BBOX_AREA_DEG2 + 1e-9) { "Gebied te groot (max. 1 graad²): zoom verder in" }
        return DotNlMapper.map(api.features(bbox.toQuery()), id)
    }

    override suspend fun location(id: String, latitude: Double, longitude: Double): ChargingLocation? {
        val box = Geo.boxAroundDegrees(latitude, longitude, SINGLE_LOOKUP_DELTA)
        val all = DotNlMapper.map(api.features(box.toQuery()), this.id)
        return all.firstOrNull { it.id == id }
    }

    companion object {
        const val ID = "dotnl"
        /** ±0,003° ≈ ±330 m rond de opgeslagen coördinaat. */
        const val SINGLE_LOOKUP_DELTA = 0.003

        fun BoundingBox.toQuery(): String =
            listOf(minLon, minLat, maxLon, maxLat).joinToString(",") { String.format(Locale.US, "%.6f", it) }
    }
}
