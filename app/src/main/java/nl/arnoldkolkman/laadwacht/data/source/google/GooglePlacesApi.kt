package nl.arnoldkolkman.laadwacht.data.source.google

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** API-key en Android-restrictieheaders worden door een interceptor toegevoegd. */
interface GooglePlacesApi {
    @POST("v1/places:searchNearby")
    suspend fun searchNearby(
        @Body body: SearchNearbyRequest,
        @Header("X-Goog-FieldMask") fieldMask: String = SEARCH_FIELDS,
    ): SearchNearbyResponse

    @GET("v1/places/{id}")
    suspend fun details(
        @Path("id") placeId: String,
        @Header("X-Goog-FieldMask") fieldMask: String = DETAIL_FIELDS,
        @Query("languageCode") languageCode: String = "nl",
    ): PlaceDto

    companion object {
        const val BASE_URL = "https://places.googleapis.com/"
        private const val FIELDS = "id,displayName,formattedAddress,shortFormattedAddress,location,evChargeOptions"
        val SEARCH_FIELDS = FIELDS.split(",").joinToString(",") { "places.$it" }
        const val DETAIL_FIELDS = FIELDS
    }
}
