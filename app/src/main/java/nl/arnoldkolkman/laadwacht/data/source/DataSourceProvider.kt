package nl.arnoldkolkman.laadwacht.data.source

import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import nl.arnoldkolkman.laadwacht.data.settings.SettingsRepository
import nl.arnoldkolkman.laadwacht.data.source.dotnl.DotNlApi
import nl.arnoldkolkman.laadwacht.data.source.dotnl.DotNlDataSource
import nl.arnoldkolkman.laadwacht.data.source.dotnl.DotNlMapper
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import javax.inject.Inject
import javax.inject.Singleton

/** Kiest de actieve [ChargingDataSource] op basis van de instellingen. */
@Singleton
class DataSourceProvider @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val settings: SettingsRepository,
) {
    private val dotNl: ChargingDataSource by lazy {
        DotNlDataSource(retrofit(DotNlApi.BASE_URL, okHttpClient).create(DotNlApi::class.java))
    }

    private var proxyKey: Pair<String, String>? = null
    private var proxy: ChargingDataSource? = null

    suspend fun current(): ChargingDataSource {
        val s = settings.settings.first()
        return when (DataSourceType.fromId(s.dataSourceId)) {
            DataSourceType.DOT_NL -> dotNl
            DataSourceType.PROXY -> proxyFor(s.proxyUrl, s.apiKey) ?: dotNl
        }
    }

    @Synchronized
    private fun proxyFor(url: String, apiKey: String): ChargingDataSource? {
        val base = url.trim().takeIf { it.startsWith("http") } ?: return null
        val normalized = if (base.endsWith("/")) base else "$base/"
        val key = normalized to apiKey
        if (proxyKey != key) {
            val client = okHttpClient.newBuilder().apply {
                if (apiKey.isNotBlank()) addInterceptor { chain ->
                    chain.proceed(chain.request().newBuilder().header("X-Api-Key", apiKey).build())
                }
            }.build()
            proxy = DotNlDataSource(
                retrofit(normalized, client).create(DotNlApi::class.java),
                id = DataSourceType.PROXY.id,
                displayName = "Proxy ($normalized)",
            )
            proxyKey = key
        }
        return proxy
    }

    private fun retrofit(baseUrl: String, client: OkHttpClient): Retrofit {
        val json: Json = DotNlMapper.json
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
    }
}
