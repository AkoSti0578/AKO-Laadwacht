package nl.arnoldkolkman.laadwacht.data.source

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import nl.arnoldkolkman.laadwacht.data.source.google.GooglePlacesMapper
import nl.arnoldkolkman.laadwacht.domain.LocationMerger
import nl.arnoldkolkman.laadwacht.model.BoundingBox
import nl.arnoldkolkman.laadwacht.model.ChargingLocation
import kotlin.coroutines.cancellation.CancellationException

/**
 * DOT-NL als basis, aangevuld met Google Places voor laders die niet bij NDW staan.
 * Faalt Google (key, quotum), dan blijft DOT-NL gewoon werken.
 */
class CompositeDataSource(
    private val primary: ChargingDataSource,
    private val secondary: ChargingDataSource,
    private val report: suspend (String) -> Unit,
) : ChargingDataSource {

    override val id = "${primary.id}+${secondary.id}"
    override val displayName = "${primary.displayName} + ${secondary.displayName}"

    override suspend fun locationsIn(bbox: BoundingBox): List<ChargingLocation> = coroutineScope {
        val extra = async {
            try {
                secondary.locationsIn(bbox).also { report("OK · ${secondary.displayName} → ${it.size} locaties") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                report("FOUT · ${secondary.displayName} → ${e.javaClass.simpleName}: ${e.message}")
                emptyList()
            }
        }
        val base = primary.locationsIn(bbox)
        LocationMerger.merge(base, extra.await())
    }

    override suspend fun location(id: String, latitude: Double, longitude: Double): ChargingLocation? =
        if (id.startsWith(GooglePlacesMapper.ID_PREFIX)) secondary.location(id, latitude, longitude)
        else primary.location(id, latitude, longitude)
}
