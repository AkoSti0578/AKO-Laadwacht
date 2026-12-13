package nl.arnoldkolkman.laadwacht.model

import java.time.Instant

/** Connectortypen zoals de app ze filtert. OCPI-waarden die we niet kennen worden [OTHER]. */
enum class ConnectorType(val label: String) {
    TYPE2("Type 2"),
    CCS("CCS"),
    CHADEMO("CHAdeMO"),
    OTHER("Overig");

    companion object {
        fun fromOcpi(value: String?): ConnectorType = when (value) {
            "IEC_62196_T2" -> TYPE2
            "IEC_62196_T2_COMBO" -> CCS
            "CHADEMO" -> CHADEMO
            else -> OTHER
        }
    }
}

enum class PowerType(val label: String) {
    AC1("AC 1-fase"),
    AC3("AC 3-fase"),
    DC("DC"),
    UNKNOWN("?");

    companion object {
        fun fromOcpi(value: String?): PowerType = when (value) {
            "AC_1_PHASE", "AC1" -> AC1
            "AC_3_PHASE", "AC3" -> AC3
            "DC" -> DC
            else -> UNKNOWN
        }
    }
}

/**
 * Groep connectoren op één locatie met hetzelfde type en vermogen. DOT-NL levert per groep
 * alleen tellingen ([available] van [total]), geen status per EVSE.
 */
data class ConnectorGroup(
    val connectorType: ConnectorType,
    val rawConnectorType: String?,
    val format: String?,
    val powerType: PowerType,
    val powerMaxKw: Double,
    val available: Int,
    val total: Int,
    /** false als de bron wel het aantal punten kent maar niet hoeveel er vrij zijn (Google zonder live data). */
    val availabilityKnown: Boolean = true,
)

data class ChargingLocation(
    val id: String,
    val latitude: Double,
    val longitude: Double,
    val address: String,
    val operatorName: String?,
    val ownerName: String?,
    val lastUpdated: Instant?,
    val groups: List<ConnectorGroup>,
    val sourceId: String,
)

enum class AvailabilityStatus { AVAILABLE, OCCUPIED, UNKNOWN }

data class AvailabilitySummary(
    val available: Int,
    val total: Int,
    val status: AvailabilityStatus,
    val maxPowerKw: Double,
    val connectorTypes: Set<ConnectorType>,
    /** false als van minstens één groep de beschikbaarheid onbekend is. */
    val availabilityKnown: Boolean = true,
)

data class LatLon(val latitude: Double, val longitude: Double)

data class BoundingBox(val minLon: Double, val minLat: Double, val maxLon: Double, val maxLat: Double) {
    val areaDeg2: Double get() = (maxLon - minLon) * (maxLat - minLat)
    fun contains(lat: Double, lon: Double) = lat in minLat..maxLat && lon in minLon..maxLon
}
