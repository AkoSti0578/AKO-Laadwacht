package nl.arnoldkolkman.laadwacht.data.source.dotnl

import retrofit2.http.GET
import retrofit2.http.Query

interface DotNlApi {
    /** bbox = "minLon,minLat,maxLon,maxLat"; max. 1 graad², max. 1000 features. */
    @GET("api/rest/geojson/dynamic-road-status/charge-point-data/v1/features")
    suspend fun features(@Query("bbox", encoded = true) bbox: String): FeatureCollectionDto

    companion object {
        const val BASE_URL = "https://dotnl.ndw.nu/"
    }
}
