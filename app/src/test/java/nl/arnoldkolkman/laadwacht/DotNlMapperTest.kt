package nl.arnoldkolkman.laadwacht

import nl.arnoldkolkman.laadwacht.data.source.dotnl.DotNlMapper
import nl.arnoldkolkman.laadwacht.model.ConnectorType
import nl.arnoldkolkman.laadwacht.model.PowerType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class DotNlMapperTest {

    private val sample = DotNlMapper.parse(TestData.read("sample-response.json"))
    private val multi = DotNlMapper.parse(TestData.read("sample-response-multi.json"))

    @Test
    fun parsesAllFeatures() {
        assertEquals(45, sample.size)
        assertEquals(14, multi.size)
    }

    @Test
    fun mapsFirstFeatureFieldByField() {
        val loc = sample.first { it.id == "NL-505-91150598" }
        assertEquals(52.313805, loc.latitude, 1e-9) // GeoJSON is [lon, lat]
        assertEquals(5.927325, loc.longitude, 1e-9)
        assertEquals("Hanendorperweg 102", loc.address)
        assertEquals("50five", loc.operatorName)
        assertEquals(Instant.parse("2026-12-13T01:58:16Z"), loc.lastUpdated)
        val g = loc.groups.single()
        assertEquals(ConnectorType.TYPE2, g.connectorType)
        assertEquals("SOCKET", g.format)
        assertEquals(PowerType.AC3, g.powerType)
        assertEquals(11.04, g.powerMaxKw, 1e-9)
        assertEquals(4, g.available)
        assertEquals(4, g.total)
    }

    @Test
    fun nullOperatorFieldsAreHandled() {
        val loc = sample.first { it.id == "NL-NUO-6158e7ee-8086-479f-8cd8-70accbbcbd32" }
        assertEquals("Vattenfall InCharge", loc.operatorName)
        assertNull(loc.ownerName)
    }

    @Test
    fun mapsDcConnectorTypes() {
        val fastned = multi.first { it.id == "NL-FAS-31063" }
        assertEquals(setOf(ConnectorType.CCS, ConnectorType.CHADEMO), fastned.groups.map { it.connectorType }.toSet())
        assertTrue(fastned.groups.all { it.powerType == PowerType.DC })
        assertEquals(300.0, fastned.groups.maxOf { it.powerMaxKw }, 1e-9)
    }

    @Test
    fun toleratesUnknownFieldsAndMissingValues() {
        val json = """
            {"type":"FeatureCollection","extra":1,"features":[
              {"type":"Feature","id":"X","geometry":{"type":"Point","coordinates":[6.0,52.0]},
               "properties":{"availabilities":[{"connector_type":"DOMESTIC_F","total":1,"new_field":true}],"address":null}},
              {"type":"Feature","id":"NO_GEOMETRY","properties":{}}
            ]}
        """.trimIndent()
        val list = DotNlMapper.parse(json)
        assertEquals(1, list.size)
        assertEquals("X", list[0].address)
        assertEquals(ConnectorType.OTHER, list[0].groups.single().connectorType)
        assertEquals(0, list[0].groups.single().available)
        assertNull(list[0].lastUpdated)
    }
}
