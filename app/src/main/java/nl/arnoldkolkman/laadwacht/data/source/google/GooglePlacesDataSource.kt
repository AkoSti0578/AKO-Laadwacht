package nl.arnoldkolkman.laadwacht.data.source.google

import nl.arnoldkolkman.laadwacht.data.source.ChargingDataSource
import nl.arnoldkolkman.laadwacht.domain.Geo
import nl.arnoldkolkman.laadwacht.model.BoundingBox
import nl.arnoldkolkman.laadwacht.model.ChargingLocation
import java.time.Instant

/**
 * Google Places API (New). Nearby Search geeft max. 20 laadstations, gesorteerd op afstand tot het
 * midden van het gebied. Daarom is Google hier vooral een aanvulling op DOT-NL.
 *
 * Elke call kost geld (met een gratis maandtegoed). Om kosten te beperken:
 * - geen call bij grote gebieden (uitgezoomde kaart),
 * - identieke gebieden worden [CACHE_MS] lang uit een cache bediend.
 */
class GooglePlacesDataSource(private val api: GooglePlacesApi) : ChargingDataSource {

    override val id = ID
    override val displayName = "Google Places"

    private data class CacheEntry(val at: Long, val locations: List<ChargingLocation>)
    private val cache = LinkedHashMap<String, CacheEntry>()

    override suspend fun locationsIn(bbox: BoundingBox): List<ChargingLocation> {
        if (bbox.areaDeg2 > MAX_AREA_DEG2) return emptyList()
        val key = listOf(bbox.minLon, bbox.minLat, bbox.maxLon, bbox.maxLat).joinToString(",") { "%.3f".format(java.util.Locale.US, it) }
        val now = System.currentTimeMillis()
        synchronized(cache) {
            cache[key]?.takeIf { now - it.at < CACHE_MS }?.let { return it.locations }
        }
        val centerLat = (bbox.minLat + bbox.maxLat) / 2
        val centerLon = (bbox.minLon + bbox.maxLon) / 2
        // Cirkel die het hele gebied omvat (Google: max. 50 km)
        val radius = Geo.distanceMeters(centerLat, centerLon, bbox.maxLat, bbox.maxLon).coerceIn(100.0, 50_000.0)
        val response = api.searchNearby(
            SearchNearbyRequest(locationRestriction = LocationRestriction(Circle(LatLngDto(centerLat, centerLon), radius))),
        )
        val fetchedAt = Instant.now()
        val result = response.places.mapNotNull { GooglePlacesMapper.map(it, fetchedAt) }
        synchronized(cache) {
            cache[key] = CacheEntry(now, result)
            while (cache.size > 20) cache.remove(cache.keys.first())
        }
        return result
    }

    override suspend fun location(id: String, latitude: Double, longitude: Double): ChargingLocation? {
        if (!id.startsWith(GooglePlacesMapper.ID_PREFIX)) return null
        return GooglePlacesMapper.map(api.details(id.removePrefix(GooglePlacesMapper.ID_PREFIX)))
    }

    companion object {
        const val ID = "google"
        /** ~ 30 × 30 km; groter heeft geen zin met max. 20 resultaten. */
        const val MAX_AREA_DEG2 = 0.12
        const val CACHE_MS = 120_000L
    }
}
