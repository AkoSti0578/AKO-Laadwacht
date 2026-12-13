package nl.arnoldkolkman.laadwacht.data

import nl.arnoldkolkman.laadwacht.data.diagnostics.DiagnosticsRepository
import nl.arnoldkolkman.laadwacht.data.source.DataSourceProvider
import nl.arnoldkolkman.laadwacht.model.BoundingBox
import nl.arnoldkolkman.laadwacht.model.ChargingLocation
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException

@Singleton
class ChargingRepository @Inject constructor(
    private val sources: DataSourceProvider,
    private val diagnostics: DiagnosticsRepository,
) {
    /** Laatst bekende versie per locatie, zodat het detailscherm direct iets kan tonen. */
    private val cache = ConcurrentHashMap<String, ChargingLocation>()

    fun cached(id: String): ChargingLocation? = cache[id]

    suspend fun locationsIn(bbox: BoundingBox): Result<List<ChargingLocation>> {
        val source = sources.current()
        val what = String.format(Locale.US, "bbox %.3f,%.3f,%.3f,%.3f", bbox.minLon, bbox.minLat, bbox.maxLon, bbox.maxLat)
        return call(source.displayName, what) { source.locationsIn(bbox) }
            .onSuccess { list -> list.forEach { cache[it.id] = it } }
    }

    suspend fun location(id: String, latitude: Double, longitude: Double): Result<ChargingLocation?> {
        val source = sources.current()
        return call(source.displayName, "locatie $id") { source.location(id, latitude, longitude) }
            .onSuccess { it?.let { loc -> cache[loc.id] = loc } }
    }

    private suspend fun <T> call(source: String, what: String, block: suspend () -> T): Result<T> {
        val started = System.currentTimeMillis()
        return try {
            val result = block()
            val ms = System.currentTimeMillis() - started
            val size = when (result) {
                is List<*> -> "${result.size} locaties"
                null -> "niet gevonden"
                else -> "gevonden"
            }
            diagnostics.apiCall("OK · $source · $what → $size (${ms} ms)")
            Result.success(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            diagnostics.apiCall("FOUT · $source · $what → ${e.javaClass.simpleName}: ${e.message}")
            Result.failure(e)
        }
    }
}
