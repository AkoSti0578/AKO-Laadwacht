package nl.arnoldkolkman.laadwacht.domain

import nl.arnoldkolkman.laadwacht.model.ChargingLocation

/** Voegt locaties van een aanvullende bron toe, zonder dubbelingen met de primaire bron. */
object LocationMerger {

    /** Binnen deze afstand met dezelfde connectortypen = dezelfde locatie. */
    const val SAME_PLACE_METERS = 60.0

    fun merge(primary: List<ChargingLocation>, extra: List<ChargingLocation>): List<ChargingLocation> {
        val added = extra.filter { candidate ->
            val types = candidate.groups.map { it.connectorType }.toSet()
            primary.none { p ->
                Geo.distanceMeters(p.latitude, p.longitude, candidate.latitude, candidate.longitude) <= SAME_PLACE_METERS &&
                    p.groups.map { it.connectorType }.toSet().containsAll(types)
            }
        }
        return primary + added
    }
}
