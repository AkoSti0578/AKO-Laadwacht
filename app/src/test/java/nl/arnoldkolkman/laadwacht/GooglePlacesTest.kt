package nl.arnoldkolkman.laadwacht

import nl.arnoldkolkman.laadwacht.data.source.dotnl.DotNlMapper
import nl.arnoldkolkman.laadwacht.data.source.google.GooglePlacesApi
import nl.arnoldkolkman.laadwacht.data.source.google.GooglePlacesMapper
import nl.arnoldkolkman.laadwacht.data.source.google.SearchNearbyRequest
import nl.arnoldkolkman.laadwacht.domain.AvailabilityAggregator
import nl.arnoldkolkman.laadwacht.domain.Format
import nl.arnoldkolkman.laadwacht.domain.LocationFilter
import nl.arnoldkolkman.laadwacht.domain.LocationMerger
import nl.arnoldkolkman.laadwacht.model.AvailabilityStatus
import nl.arnoldkolkman.laadwacht.model.ConnectorType
import nl.arnoldkolkman.laadwacht.model.PowerType
import nl.arnoldkolkman.laadwacht.data.source.google.Circle
import nl.arnoldkolkman.laadwacht.data.source.google.LatLngDto
import nl.arnoldkolkman.laadwacht.data.source.google.LocationRestriction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class GooglePlacesTest {

    private val now = Instant.parse("2026-12-13T18:00:00Z")
    private val places = GooglePlacesMapper.parseSearch(TestData.read("google-places-sample.json"))

    @Test
    fun mapsPlacesWithConnectorInfo() {
        assertEquals(2, places.size) // zonder evChargeOptions overgeslagen
        val fasna = places.first { it.id == "google:ChIJtestFasna60kW" }
        assertEquals("Laan van Fasna 1, Vaassen", fasna.address)
        assertEquals("Snellader Laan van Fasna", fasna.operatorName)
        assertEquals(52.2871, fasna.latitude, 1e-9)
        val g = fasna.groups.single()
        assertEquals(ConnectorType.CCS, g.connectorType)
        assertEquals(PowerType.DC, g.powerType)
        assertEquals(60.0, g.powerMaxKw, 1e-9)
        assertEquals(1, g.available)
        assertEquals(2, g.total)
        assertTrue(g.availabilityKnown)
        assertEquals(Instant.parse("2026-12-13T17:30:00Z"), fasna.lastUpdated)
        assertEquals(AvailabilityStatus.AVAILABLE, AvailabilityAggregator.summarize(fasna, LocationFilter(), now).status)
    }

    @Test
    fun missingAvailableCountIsUnknownNotOccupied() {
        val noLive = places.first { it.id == "google:ChIJtestNoLiveData" }
        assertFalse(noLive.groups.single().availabilityKnown)
        val s = AvailabilityAggregator.summarize(noLive, LocationFilter(), now)
        assertEquals(AvailabilityStatus.UNKNOWN, s.status)
        assertEquals(2, s.total)
        assertEquals("2 punten · status onbekend", Format.availability(s))
    }

    @Test
    fun requestSerializesAsPlacesApiExpects() {
        val body = GooglePlacesMapper.json.encodeToString(
            SearchNearbyRequest.serializer(),
            SearchNearbyRequest(locationRestriction = LocationRestriction(Circle(LatLngDto(52.28, 5.96), 5000.0))),
        )
        assertTrue(body.contains("\"includedTypes\":[\"electric_vehicle_charging_station\"]"))
        assertTrue(body.contains("\"rankPreference\":\"DISTANCE\""))
        assertTrue(body.contains("\"circle\":{\"center\":{\"latitude\":52.28,\"longitude\":5.96},\"radius\":5000.0}"))
        assertTrue(GooglePlacesApi.SEARCH_FIELDS.split(",").all { it.startsWith("places.") })
        assertTrue("places.evChargeOptions" in GooglePlacesApi.SEARCH_FIELDS)
    }

    @Test
    fun mergeAddsOnlyLocationsMissingFromDotNl() {
        val dotNl = DotNlMapper.parse(TestData.read("sample-response.json"))
        // Een Google-dubbel van een DOT-NL-locatie (zelfde plek, zelfde type) + de Fasna-lader
        val vuurdoorn = dotNl.first { it.address == "Vuurdoornstraat 51" }
        val duplicate = places.first { it.id.endsWith("NoLiveData") }.copy(latitude = vuurdoorn.latitude + 0.0002, longitude = vuurdoorn.longitude)
        val merged = LocationMerger.merge(dotNl, listOf(duplicate) + places.filter { it.id.endsWith("Fasna60kW") })
        assertEquals(dotNl.size + 1, merged.size)
        assertTrue(merged.any { it.id == "google:ChIJtestFasna60kW" })
        assertFalse(merged.any { it.id == duplicate.id })
    }

    @Test
    fun differentConnectorAtSamePlaceIsKept() {
        // DOT-NL kent op deze plek alleen AC Type 2; een DC-lader van Google op dezelfde plek blijft staan
        val dotNl = DotNlMapper.parse(TestData.read("sample-response.json"))
        val ac = dotNl.first { it.address == "Vuurdoornstraat 51" }
        val dcHere = places.first { it.id.endsWith("Fasna60kW") }.copy(latitude = ac.latitude, longitude = ac.longitude)
        assertEquals(dotNl.size + 1, LocationMerger.merge(dotNl, listOf(dcHere)).size)
    }
}
