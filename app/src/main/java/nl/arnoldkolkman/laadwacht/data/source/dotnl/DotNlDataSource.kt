package nl.arnoldkolkman.laadwacht.data.source.dotnl

import nl.arnoldkolkman.laadwacht.data.source.ChargingDataSource
import nl.arnoldkolkman.laadwacht.domain.Geo
import nl.arnoldkolkman.laadwacht.model.BoundingBox
import nl.arnoldkolkman.laadwacht.model.ChargingLocation
import kotlinx.coroutines.delay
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
        val result = LinkedHashMap<String, ChargingLocation>()
        fetchTiled(bbox, depth = 0, into = result)
        return result.values.toList()
    }

    /**
     * DOT-NL geeft max. [MAX_FEATURES] features per call en kapt de rest stilzwijgend af.
     * Zit een antwoord op dat maximum, dan splitsen we het gebied in vier en halen we elk deel apart op.
     */
    private suspend fun fetchTiled(bbox: BoundingBox, depth: Int, into: MutableMap<String, ChargingLocation>) {
        val features = api.features(bbox.toQuery())
        if (features.features.size < MAX_FEATURES || depth >= MAX_SPLIT_DEPTH) {
            DotNlMapper.map(features, id).forEach { into[it.id] = it }
            return
        }
        val midLon = (bbox.minLon + bbox.maxLon) / 2
        val midLat = (bbox.minLat + bbox.maxLat) / 2
        listOf(
            BoundingBox(bbox.minLon, bbox.minLat, midLon, midLat),
            BoundingBox(midLon, bbox.minLat, bbox.maxLon, midLat),
            BoundingBox(bbox.minLon, midLat, midLon, bbox.maxLat),
            BoundingBox(midLon, midLat, bbox.maxLon, bbox.maxLat),
        ).forEach { tile ->
            delay(REQUEST_SPACING_MS) // ruim onder de limiet van 10 requests/s
            fetchTiled(tile, depth + 1, into)
        }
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
        const val MAX_FEATURES = 1000
        /** 1 + 4 + 16 + 64 calls in het ergste geval; in de praktijk 1 of 5. */
        const val MAX_SPLIT_DEPTH = 3
        const val REQUEST_SPACING_MS = 120L

        fun BoundingBox.toQuery(): String =
            listOf(minLon, minLat, maxLon, maxLat).joinToString(",") { String.format(Locale.US, "%.6f", it) }
    }
}
