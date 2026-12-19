package com.example.data.remote

import com.example.data.model.ServiceArea
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class PostcodeLookupResponse(
    val status: Int,
    val result: PostcodeResult?
)

@JsonClass(generateAdapter = true)
data class PostcodeResult(
    val postcode: String,
    val latitude: Double,
    val longitude: Double,
    @Json(name = "admin_district") val adminDistrict: String? = null,
    val region: String? = null,
    val country: String? = null
)

data class ValidatedPostcode(
    val formattedPostcode: String,
    val latitude: Double,
    val longitude: Double,
    val adminDistrict: String,
    val region: String,
    val suggestedArea: ServiceArea
)

interface PostcodesApi {
    @GET("postcodes/{postcode}")
    suspend fun lookupPostcode(@Path("postcode") postcode: String): PostcodeLookupResponse
}

class PostcodesRepository(
    private val api: PostcodesApi = createDefaultApi()
) {
    fun normalizePostcode(raw: String): String =
        raw.trim().uppercase().replace("\\s+".toRegex(), " ")

    fun isRoughlyValidUkPostcodeFormat(raw: String): Boolean {
        val cleaned = raw.trim().uppercase().replace("\\s+".toRegex(), "")
        // Standard UK postcode structure (e.g., B152TT, SW152PU, B11AA, SW1A1AA)
        val ukRegex = Regex("^[A-Z]{1,2}[0-9][A-Z0-9]?[0-9][A-Z]{2}$")
        return ukRegex.matches(cleaned)
    }

    suspend fun validateAndGeocode(rawPostcode: String): Result<ValidatedPostcode> {
        val normalized = normalizePostcode(rawPostcode)
        if (!isRoughlyValidUkPostcodeFormat(normalized)) {
            return Result.failure(
                IllegalArgumentException("Enter a valid UK postcode (e.g. B15 2TT or SW15 2PU).")
            )
        }
        return try {
            val compacted = normalized.replace(" ", "")
            val response = api.lookupPostcode(compacted)
            val result = response.result
            if (response.status != 200 || result == null) {
                Result.failure(IllegalArgumentException("Postcode '$normalized' was not found on postcodes.io."))
            } else {
                val suggestedArea = inferArea(result.latitude, result.longitude, result.adminDistrict)
                Result.success(
                    ValidatedPostcode(
                        formattedPostcode = result.postcode,
                        latitude = result.latitude,
                        longitude = result.longitude,
                        adminDistrict = result.adminDistrict ?: result.region ?: "UK",
                        region = result.region ?: "",
                        suggestedArea = suggestedArea
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: retrofit2.HttpException) {
            if (e.code() == 404) {
                Result.failure(IllegalArgumentException("Postcode '$normalized' not found. Please check spelling."))
            } else {
                Result.failure(IllegalStateException("postcodes.io returned HTTP ${e.code()}. Please try again."))
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Could not reach free postcodes.io API: ${e.localizedMessage ?: "Network error"}"))
        }
    }

    companion object {
        fun inferArea(lat: Double, lng: Double, adminDistrict: String?): ServiceArea {
            val district = adminDistrict?.lowercase().orEmpty()
            return when {
                district.contains("birmingham") || district.contains("solihull") ||
                    district.contains("sandwell") || district.contains("dudley") ||
                    district.contains("walsall") || district.contains("coventry") ->
                    ServiceArea.BIRMINGHAM
                district.contains("wandsworth") || district.contains("lambeth") ||
                    district.contains("merton") || district.contains("richmond") ||
                    district.contains("kingston") || district.contains("sutton") ||
                    district.contains("croydon") || district.contains("hammersmith") ||
                    district.contains("kensington") ->
                    ServiceArea.SOUTH_WEST_LONDON
                lat >= 52.0 -> ServiceArea.BIRMINGHAM
                else -> ServiceArea.SOUTH_WEST_LONDON
            }
        }

        private fun createDefaultApi(): PostcodesApi {
            val logger = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            val client = OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(12, TimeUnit.SECONDS)
                .addInterceptor(logger)
                .build()
            val moshi = Moshi.Builder()
                .addLast(KotlinJsonAdapterFactory())
                .build()
            return Retrofit.Builder()
                .baseUrl("https://api.postcodes.io/")
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(PostcodesApi::class.java)
        }
    }
}
