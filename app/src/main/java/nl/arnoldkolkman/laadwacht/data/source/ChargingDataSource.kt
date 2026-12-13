package nl.arnoldkolkman.laadwacht.data.source

import nl.arnoldkolkman.laadwacht.model.BoundingBox
import nl.arnoldkolkman.laadwacht.model.ChargingLocation

/**
 * Uitwisselbare bron voor laadlocaties en hun beschikbaarheid.
 *
 * Een nieuwe bron toevoegen (bijv. TomTom of Google Places, zie README):
 * 1. Implementeer deze interface.
 * 2. Voeg een [DataSourceType] toe en geef die in [DataSourceProvider] terug.
 * 3. API-keys komen uit de instellingen, nooit hardcoded.
 */
interface ChargingDataSource {
    val id: String
    val displayName: String

    /** Alle locaties binnen [bbox]. Gooit een exceptie bij netwerk- of parsefouten. */
    suspend fun locationsIn(bbox: BoundingBox): List<ChargingLocation>

    /** Actuele status van één locatie. [latitude]/[longitude] helpen bronnen zonder lookup per ID. */
    suspend fun location(id: String, latitude: Double, longitude: Double): ChargingLocation?
}

enum class DataSourceType(val id: String, val label: String) {
    DOT_NL("dotnl", "DOT-NL (NDW): gratis, geen key"),
    DOT_NL_GOOGLE("dotnl+google", "DOT-NL + Google Places als aanvulling (key nodig)"),
    GOOGLE("google", "Alleen Google Places (key nodig, max. 20 per gebied)"),
    PROXY("proxy", "Eigen proxy (DOT-NL GeoJSON-formaat)");

    val usesGoogle get() = this == DOT_NL_GOOGLE || this == GOOGLE

    companion object {
        fun fromId(id: String?) = entries.firstOrNull { it.id == id } ?: DOT_NL
    }
}
