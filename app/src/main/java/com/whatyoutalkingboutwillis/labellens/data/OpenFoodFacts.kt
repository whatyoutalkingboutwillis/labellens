package com.whatyoutalkingboutwillis.labellens.data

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
    @SerialName("additives_tags") val additivesTags: List<String> = emptyList(),
    @SerialName("nutriscore_grade") val nutriscoreGrade: String? = null,
    val categories: String? = null,
    val quantity: String? = null,
    @SerialName("image_front_small_url") val imageFrontSmallUrl: String? = null,
    @SerialName("image_front_url") val imageFrontUrl: String? = null,
    @SerialName("serving_size") val servingSize: String? = null,
    @SerialName("serving_quantity") val servingQuantity: Double? = null,
    val nutriments: Nutriments? = null,
)

@Serializable
data class Nutriments(
    @SerialName("energy-kcal_100g") val energyKcal100g: Double? = null,
    @SerialName("sugars_100g") val sugars100g: Double? = null,
    @SerialName("salt_100g") val salt100g: Double? = null,
    @SerialName("saturated-fat_100g") val saturatedFat100g: Double? = null,
    @SerialName("carbohydrates_100g") val carbohydrates100g: Double? = null,
    @SerialName("proteins_100g") val proteins100g: Double? = null,
    @SerialName("fiber_100g") val fiber100g: Double? = null,
    @SerialName("fat_100g") val fat100g: Double? = null,
    @SerialName("energy-kcal_serving") val energyKcalServing: Double? = null,
    @SerialName("sugars_serving") val sugarsServing: Double? = null,
    @SerialName("salt_serving") val saltServing: Double? = null,
    @SerialName("saturated-fat_serving") val saturatedFatServing: Double? = null,
    @SerialName("carbohydrates_serving") val carbohydratesServing: Double? = null,
    @SerialName("proteins_serving") val proteinsServing: Double? = null,
    @SerialName("fiber_serving") val fiberServing: Double? = null,
    @SerialName("fat_serving") val fatServing: Double? = null,
)

sealed interface OffResult {
    /** @param source which product database answered, e.g. "Open Food Facts". */
    data class Found(val product: OffProduct, val source: String) : OffResult
    data object NotFound : OffResult
    data class Error(val message: String) : OffResult
}

/**
 * Looks a barcode up across the Open*Facts family — food first, then pet food,
 * general products and cosmetics. Same API shape on every host; first hit wins.
 */
object ProductLookup {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    private data class Source(val name: String, val host: String)

    private val SOURCES = listOf(
        Source("Open Food Facts", "https://world.openfoodfacts.org/api/v2/product/"),
        Source("Open Pet Food Facts", "https://world.openpetfoodfacts.org/api/v2/product/"),
        Source("Open Products Facts", "https://world.openproductsfacts.org/api/v2/product/"),
        Source("Open Beauty Facts", "https://world.openbeautyfacts.org/api/v2/product/"),
    )

    private const val USER_AGENT = "LabelLens/0.2 (Android; https://github.com/raidel/LabelLens)"

    fun lookup(barcode: String): OffResult {
        val fields = listOf(
            "product_name",
            "brands",
            "ingredients_text",
            "allergens_tags",
            "additives_tags",
            "nutriscore_grade",
            "categories",
            "quantity",
            "serving_size",
            "serving_quantity",
            "image_front_small_url",
            "image_front_url",
            "nutriments",
        ).joinToString(",")

        var lastError: String? = null
        var sawCleanResponse = false

        for (source in SOURCES) {
            val url = "${source.host}$barcode.json?fields=$fields"
            val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
            try {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        lastError = "HTTP ${response.code} from ${source.name}"
                        return@use
                    }
                    sawCleanResponse = true
                    val body = response.body.string()
                    val parsed = json.decodeFromString(OffResponse.serializer(), body)
                    val product = parsed.product
                    if (parsed.status == 1 && product != null) {
                        return OffResult.Found(product, source.name)
                    }
                }
            } catch (e: Exception) {
                lastError = e.message ?: "Network error"
            }
        }
        // A clean 200 from any source (even "not here") beats a network error elsewhere.
        return if (sawCleanResponse) OffResult.NotFound
        else OffResult.Error(lastError ?: "No product database reachable")
    }
}
