package nl.arnoldkolkman.laadwacht.data.source

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import nl.arnoldkolkman.laadwacht.data.diagnostics.DiagnosticsRepository
import nl.arnoldkolkman.laadwacht.data.source.google.AppSignature
import nl.arnoldkolkman.laadwacht.data.source.google.GooglePlacesApi
import nl.arnoldkolkman.laadwacht.data.source.google.GooglePlacesDataSource
import nl.arnoldkolkman.laadwacht.data.source.google.GooglePlacesMapper
import nl.arnoldkolkman.laadwacht.model.ChargingLocation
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
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val settings: SettingsRepository,
    private val diagnostics: DiagnosticsRepository,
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
            DataSourceType.DOT_NL_GOOGLE -> googleFor(s.googleApiKey)
                ?.let { CompositeDataSource(dotNl, it) { msg -> diagnostics.secondaryApiCall(msg) } }
                ?: dotNl
            DataSourceType.GOOGLE -> googleFor(s.googleApiKey)?.let(::googleOnly) ?: dotNl
        }
    }

    /** Alleen Google in kaart en lijst; favorieten van DOT-NL blijven wel via DOT-NL bijgewerkt. */
    private fun googleOnly(google: ChargingDataSource) = object : ChargingDataSource by google {
        override suspend fun location(id: String, latitude: Double, longitude: Double): ChargingLocation? =
            if (id.startsWith(GooglePlacesMapper.ID_PREFIX)) google.location(id, latitude, longitude)
            else dotNl.location(id, latitude, longitude)
    }

    private var googleKey: String? = null
    private var google: ChargingDataSource? = null

    @Synchronized
    private fun googleFor(apiKey: String): ChargingDataSource? {
        val key = apiKey.trim().takeIf { it.isNotEmpty() } ?: return null
        if (googleKey != key) {
            val certSha1 = AppSignature.sha1(context)
            val client = okHttpClient.newBuilder().addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("X-Goog-Api-Key", key)
                    // Maakt een key mogelijk die in Google Cloud beperkt is tot deze Android-app
                    .header("X-Android-Package", context.packageName)
                    .apply { certSha1?.let { header("X-Android-Cert", it) } }
                    .build()
                chain.proceed(request)
            }.build()
            val api = Retrofit.Builder()
                .baseUrl(GooglePlacesApi.BASE_URL)
                .client(client)
                .addConverterFactory(GooglePlacesMapper.json.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(GooglePlacesApi::class.java)
            google = GooglePlacesDataSource(api)
            googleKey = key
        }
        return google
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
