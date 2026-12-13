package nl.arnoldkolkman.laadwacht.domain

import nl.arnoldkolkman.laadwacht.model.BoundingBox
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object Geo {
    private const val EARTH_RADIUS_M = 6_371_000.0

    /** Max. bbox-oppervlak dat DOT-NL accepteert. */
    const val MAX_BBOX_AREA_DEG2 = 1.0

    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * EARTH_RADIUS_M * atan2(sqrt(a), sqrt(1 - a))
    }

    fun boxAround(lat: Double, lon: Double, radiusMeters: Double): BoundingBox {
        val dLat = Math.toDegrees(radiusMeters / EARTH_RADIUS_M)
        val dLon = Math.toDegrees(radiusMeters / (EARTH_RADIUS_M * cos(Math.toRadians(lat))))
        return BoundingBox(lon - dLon, lat - dLat, lon + dLon, lat + dLat)
    }

    fun boxAroundDegrees(lat: Double, lon: Double, delta: Double) =
        BoundingBox(lon - delta, lat - delta, lon + delta, lat + delta)
}
