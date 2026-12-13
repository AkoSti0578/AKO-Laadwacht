package nl.arnoldkolkman.laadwacht

import kotlinx.coroutines.test.runTest
import nl.arnoldkolkman.laadwacht.data.source.google.GooglePlacesApi
import nl.arnoldkolkman.laadwacht.data.source.google.GooglePlacesDataSource
import nl.arnoldkolkman.laadwacht.data.source.google.GooglePlacesMapper
import nl.arnoldkolkman.laadwacht.domain.AvailabilityAggregator
import nl.arnoldkolkman.laadwacht.domain.Format
import nl.arnoldkolkman.laadwacht.domain.Geo
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import org.junit.Assume.assumeTrue
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/**
 * Echte Google Places-call rond Vaassen. Kost een (kleine) API-call.
 * LIVE_GOOGLE=1 GOOGLE_PLACES_KEY=... ./gradlew testDebugUnitTest --tests '*GooglePlacesLiveTest*'
 */
class GooglePlacesLiveTest {
    @Test
    fun liveNearbyVaassen() = runTest {
        assumeTrue(System.getenv("LIVE_GOOGLE") == "1")
        val key = System.getenv("GOOGLE_PLACES_KEY") ?: "via-proxy"
        val client = OkHttpClient.Builder().addInterceptor { c ->
            c.proceed(c.request().newBuilder().header("X-Goog-Api-Key", key).build())
        }.build()
        val api = Retrofit.Builder().baseUrl(GooglePlacesApi.BASE_URL).client(client)
            .addConverterFactory(GooglePlacesMapper.json.asConverterFactory("application/json".toMediaType()))
            .build().create(GooglePlacesApi::class.java)
        val list = GooglePlacesDataSource(api).locationsIn(Geo.boxAround(52.2858, 5.9667, 2_500.0))
        println("LIVE GOOGLE: ${list.size} locaties")
        list.forEach {
            val s = AvailabilityAggregator.summarize(it)
            println("  ${it.operatorName} | ${it.address} | ${Format.availability(s)} | ${Format.power(s.maxPowerKw)} | ${it.groups.map { g -> g.rawConnectorType }}")
        }
    }
}
