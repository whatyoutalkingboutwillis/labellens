package com.raidel.labellens.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

@Serializable
data class OffResponse(
    val code: String? = null,
    val status: Int? = null,
    @SerialName("status_verbose") val statusVerbose: String? = null,
    val product: OffProduct? = null,
)

@Serializable
data class OffProduct(
    @SerialName("product_name") val productName: String? = null,
    val brands: String? = null,
    @SerialName("ingredients_text") val ingredientsText: String? = null,
    @SerialName("allergens_tags") val allergensTags: List<String> = emptyList(),
    @SerialName("nutriscore_grade") val nutriscoreGrade: String? = null,
    val categories: String? = null,
    val quantity: String? = null,
    @SerialName("image_front_small_url") val imageFrontSmallUrl: String? = null,
)

sealed interface OffResult {
    data class Found(val product: OffProduct) : OffResult
    data object NotFound : OffResult
    data class Error(val message: String) : OffResult
}

object OpenFoodFacts {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    private const val BASE = "https://world.openfoodfacts.org/api/v2/product/"
    private const val USER_AGENT = "LabelLens/0.1 (Android; https://github.com/raidel/LabelLens)"

    fun lookup(barcode: String): OffResult {
        val fields = listOf(
            "product_name",
            "brands",
            "ingredients_text",
            "allergens_tags",
            "nutriscore_grade",
            "categories",
            "quantity",
            "image_front_small_url",
        ).joinToString(",")
        val url = "$BASE$barcode.json?fields=$fields"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .build()

        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return OffResult.Error("HTTP ${response.code}")
                val body = response.body.string()
                if (body.isBlank()) return OffResult.Error("Empty response from Open Food Facts")
                val parsed = json.decodeFromString(OffResponse.serializer(), body)
                val product = parsed.product
                if (parsed.status == 1 && product != null) OffResult.Found(product)
                else OffResult.NotFound
            }
        } catch (e: Exception) {
            OffResult.Error(e.message ?: "Network error")
        }
    }
}
