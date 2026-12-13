package nl.arnoldkolkman.laadwacht

import kotlinx.coroutines.test.runTest
import nl.arnoldkolkman.laadwacht.data.source.dotnl.DotNlApi
import nl.arnoldkolkman.laadwacht.data.source.dotnl.DotNlDataSource
import nl.arnoldkolkman.laadwacht.data.source.dotnl.DotNlMapper
import nl.arnoldkolkman.laadwacht.model.BoundingBox
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/**
 * Echte call naar DOT-NL via dezelfde Retrofit-stack als de app.
 * Draait alleen met: LIVE_API=1 ./gradlew testDebugUnitTest --tests '*DotNlLiveTest*'
 */
class DotNlLiveTest {

    private val source by lazy {
        val api = Retrofit.Builder()
            .baseUrl(DotNlApi.BASE_URL)
            .client(OkHttpClient())
            .addConverterFactory(DotNlMapper.json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(DotNlApi::class.java)
        DotNlDataSource(api)
    }

    @Test
    fun liveBboxAndSingleLookup() = runTest {
        assumeTrue("Zet LIVE_API=1 om deze test te draaien", System.getenv("LIVE_API") == "1")
        val list = source.locationsIn(BoundingBox(5.90, 52.25, 6.00, 52.32))
        assertTrue("verwacht laadpalen rond Vaassen", list.isNotEmpty())
        assertTrue(list.all { it.groups.isNotEmpty() })
        val first = list.first()
        val single = source.location(first.id, first.latitude, first.longitude)
        assertEquals(first.id, single?.id)
        println("LIVE: ${list.size} locaties; ${first.address}: ${single?.groups}")
    }
}
