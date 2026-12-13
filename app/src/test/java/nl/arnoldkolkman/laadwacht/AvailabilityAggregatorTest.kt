package nl.arnoldkolkman.laadwacht

import nl.arnoldkolkman.laadwacht.data.source.dotnl.DotNlMapper
import nl.arnoldkolkman.laadwacht.domain.AvailabilityAggregator
import nl.arnoldkolkman.laadwacht.domain.LocationFilter
import nl.arnoldkolkman.laadwacht.domain.LocationListBuilder
import nl.arnoldkolkman.laadwacht.model.AvailabilityStatus
import nl.arnoldkolkman.laadwacht.model.ChargingLocation
import nl.arnoldkolkman.laadwacht.model.ConnectorGroup
import nl.arnoldkolkman.laadwacht.model.ConnectorType
import nl.arnoldkolkman.laadwacht.model.LatLon
import nl.arnoldkolkman.laadwacht.model.PowerType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class AvailabilityAggregatorTest {

    private val now = Instant.parse("2026-12-13T17:00:00Z")
    private val all = LocationFilter(connectorTypes = emptySet())
    private val sample = DotNlMapper.parse(TestData.read("sample-response.json"))
    private val multi = DotNlMapper.parse(TestData.read("sample-response-multi.json"))

    private fun group(type: ConnectorType, kw: Double, available: Int, total: Int) =
        ConnectorGroup(type, null, "SOCKET", PowerType.AC3, kw, available, total)

    private fun location(vararg groups: ConnectorGroup, updated: Instant? = now) =
        ChargingLocation("id", 52.0, 6.0, "Straat 1", "Op", null, updated, groups.toList(), "test")

    @Test
    fun someAvailableIsGreen() {
        val s = AvailabilityAggregator.summarize(sample.first { it.address == "Vuurdoornstraat 51" }, now = now)
        assertEquals(1, s.available)
        assertEquals(2, s.total)
        assertEquals(AvailabilityStatus.AVAILABLE, s.status)
    }

    @Test
    fun noneAvailableIsOrange() {
        val s = AvailabilityAggregator.summarize(sample.first { it.address == "Welgelegenweg 19" }, now = now)
        assertEquals(0, s.available)
        assertEquals(AvailabilityStatus.OCCUPIED, s.status)
        assertEquals(22.08, s.maxPowerKw, 1e-9)
    }

    @Test
    fun staleOrEmptyIsUnknown() {
        val old = location(group(ConnectorType.TYPE2, 11.0, 1, 2), updated = now.minusSeconds(8 * 24 * 3600))
        assertEquals(AvailabilityStatus.UNKNOWN, AvailabilityAggregator.summarize(old, now = now).status)
        val recentEnough = location(group(ConnectorType.TYPE2, 11.0, 1, 2), updated = now.minusSeconds(6 * 24 * 3600))
        assertEquals(AvailabilityStatus.AVAILABLE, AvailabilityAggregator.summarize(recentEnough, now = now).status)
        assertEquals(AvailabilityStatus.UNKNOWN, AvailabilityAggregator.summarize(location(), now = now).status)
        val noTimestamp = location(group(ConnectorType.TYPE2, 11.0, 1, 2), updated = null)
        assertEquals(AvailabilityStatus.UNKNOWN, AvailabilityAggregator.summarize(noTimestamp, now = now).status)
    }

    @Test
    fun multiGroupsAreSummed() {
        // Eneco Kayersdijk: CCS 3/4 + T2 0/6 + T2 1/1
        val s = AvailabilityAggregator.summarize(multi.first { it.address == "Kayersdijk 150" }, all, now)
        assertEquals(4, s.available)
        assertEquals(11, s.total)
        assertEquals(setOf(ConnectorType.CCS, ConnectorType.TYPE2), s.connectorTypes)
    }

    @Test
    fun sameEvsesWithMultipleConnectorsAreCountedOnce() {
        // Tesla: CCS 10/12 en T2 10/12, beide 150 kW → dezelfde 12 palen
        val tesla = multi.first { it.id.startsWith("US-TSL") }
        val s = AvailabilityAggregator.summarize(tesla, all, now)
        assertEquals(10, s.available)
        assertEquals(12, s.total)
    }

    @Test
    fun filterRestrictsCounts() {
        val fastned = multi.first { it.id == "NL-FAS-31063" } // CCS 4/8 + CHAdeMO 2/3
        assertEquals(6, AvailabilityAggregator.summarize(fastned, all, now).available)
        val ccsOnly = AvailabilityAggregator.summarize(fastned, LocationFilter(setOf(ConnectorType.CCS)), now)
        assertEquals(4, ccsOnly.available)
        assertEquals(8, ccsOnly.total)
        val chademo = AvailabilityAggregator.summarize(fastned, LocationFilter(setOf(ConnectorType.CHADEMO)), now)
        assertEquals(2, chademo.available)
        assertEquals(3, chademo.total)
    }

    @Test
    fun availableNeverExceedsTotal() {
        val s = AvailabilityAggregator.summarize(location(group(ConnectorType.TYPE2, 11.0, 5, 2)), now = now)
        assertEquals(2, s.available)
    }

    @Test
    fun listIsFilteredAndSortedByDistance() {
        val origin = LatLon(52.2858, 5.9667)
        val items = LocationListBuilder.build(sample, LocationFilter(minPowerKw = 20.0), origin, now)
        assertTrue(items.isNotEmpty())
        assertTrue(items.all { it.summary.maxPowerKw >= 20.0 })
        assertEquals(items.map { it.distanceMeters }, items.map { it.distanceMeters }.sortedBy { it })

        val onlyFree = LocationListBuilder.build(sample, LocationFilter(onlyAvailable = true), origin, now)
        assertTrue(onlyFree.all { it.summary.status == AvailabilityStatus.AVAILABLE })
        assertTrue(onlyFree.size < sample.size)
    }
}
