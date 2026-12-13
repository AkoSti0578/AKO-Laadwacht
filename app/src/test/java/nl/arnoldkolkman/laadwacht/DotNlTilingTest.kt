package nl.arnoldkolkman.laadwacht

import kotlinx.coroutines.test.runTest
import nl.arnoldkolkman.laadwacht.data.source.dotnl.AvailabilityDto
import nl.arnoldkolkman.laadwacht.data.source.dotnl.DotNlApi
import nl.arnoldkolkman.laadwacht.data.source.dotnl.DotNlDataSource
import nl.arnoldkolkman.laadwacht.data.source.dotnl.FeatureCollectionDto
import nl.arnoldkolkman.laadwacht.data.source.dotnl.FeatureDto
import nl.arnoldkolkman.laadwacht.data.source.dotnl.GeometryDto
import nl.arnoldkolkman.laadwacht.data.source.dotnl.PropertiesDto
import nl.arnoldkolkman.laadwacht.model.BoundingBox
import org.junit.Assert.assertEquals
import org.junit.Test

/** Nep-API die zich gedraagt als DOT-NL: max. 1000 features, de rest valt weg. */
class DotNlTilingTest {

    // 50 × 50 raster = 2500 locaties in een gebied van 0,1 × 0,1 graad
    private val all = (0 until 50).flatMap { i ->
        (0 until 50).map { j -> Triple("L-$i-$j", 5.9 + i * 0.002 + 0.001, 52.2 + j * 0.002 + 0.001) }
    }

    private inner class FakeApi : DotNlApi {
        var calls = 0
        override suspend fun features(bbox: String): FeatureCollectionDto {
            calls++
            val (minLon, minLat, maxLon, maxLat) = bbox.split(",").map(String::toDouble)
            val inside = all.filter { (_, lon, lat) -> lon in minLon..maxLon && lat in minLat..maxLat }
            return FeatureCollectionDto(
                features = inside.take(1000).map { (id, lon, lat) ->
                    FeatureDto(
                        id = id,
                        geometry = GeometryDto("Point", listOf(lon, lat)),
                        properties = PropertiesDto(address = id, availabilities = listOf(AvailabilityDto(available = 1, total = 2))),
                    )
                },
            )
        }
    }

    @Test
    fun splitsWhenApiReturnsMaximum() = runTest {
        val api = FakeApi()
        val result = DotNlDataSource(api).locationsIn(BoundingBox(5.9, 52.2, 6.0, 52.3))
        assertEquals(2500, result.size)
        assertEquals(2500, result.map { it.id }.toSet().size)
        assertEquals(5, api.calls) // 1 call op het maximum, daarna 4 kwadranten met elk 625
    }

    @Test
    fun noSplitBelowMaximum() = runTest {
        val api = FakeApi()
        val result = DotNlDataSource(api).locationsIn(BoundingBox(5.9, 52.2, 5.95, 52.25))
        assertEquals(625, result.size)
        assertEquals(1, api.calls)
    }
}
