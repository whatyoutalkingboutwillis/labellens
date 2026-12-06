package com.raidel.labellens.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

// --- Request wire types (Gemini generateContent) ---

@Serializable
data class GReq(val contents: List<GContent>)

@Serializable
data class GContent(val parts: List<GPart>)

@Serializable
data class GPart(val text: String)

// --- Response wire types ---

@Serializable
data class GResp(
    val candidates: List<GCandidate> = emptyList(),
    val error: GError? = null,
)

@Serializable
data class GCandidate(val content: GRespContent? = null)

@Serializable
data class GRespContent(val parts: List<GRespPart> = emptyList())

@Serializable
data class GRespPart(val text: String? = null)

@Serializable
data class GError(
    val code: Int? = null,
    val message: String? = null,
    val status: String? = null,
)

sealed interface AiResult {
    data object Pending : AiResult
    data class Ok(val text: String) : AiResult
    data class Unavailable(val reason: String) : AiResult
}

object Gemini {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    private const val ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/models/"
    private val JSON_MEDIA_TYPE = "application/json".toMediaType()

    /** Two short attempts: some routers/ISPs stall POST bodies to AI endpoints; retry recovers fast. */
    fun explain(model: String, apiKey: String, prompt: String): AiResult {
        if (apiKey.isBlank()) return AiResult.Unavailable("no API key configured")
        var last: AiResult = AiResult.Unavailable("unreachable")
        repeat(2) {
            last = postGenerate(model, apiKey, prompt)
            if (last is AiResult.Ok) return last
        }
        return last
    }

    private fun postGenerate(model: String, apiKey: String, prompt: String): AiResult {

        val payload = json.encodeToString(
            GReq.serializer(),
            GReq(listOf(GContent(listOf(GPart(prompt)))))
        )
        val request = Request.Builder()
            .url("$ENDPOINT$model:generateContent")
            .header("x-goog-api-key", apiKey)
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return AiResult.Unavailable("Gemini HTTP ${response.code}")
                }
                val raw = response.body.string()
                if (raw.isBlank()) return AiResult.Unavailable("empty Gemini response")
                val parsed = json.decodeFromString(GResp.serializer(), raw)
                parsed.error?.message?.let { return AiResult.Unavailable(it) }
                val text = parsed.candidates.firstOrNull()?.content?.parts
                    ?.mapNotNull { it.text }
                    ?.joinToString("\n")
                    ?.takeIf { it.isNotBlank() }
                if (text != null) AiResult.Ok(text.trim())
                else AiResult.Unavailable("no response text")
            }
        } catch (e: Exception) {
            AiResult.Unavailable(e.message ?: "network error")
        }
    }
}

fun buildProductPrompt(p: OffProduct): String {
    val ingredients = p.ingredientsText?.takeIf { it.isNotBlank() }
        ?: "(ingredient list not available in the database)"
    val allergens = if (p.allergensTags.isEmpty()) {
        "none listed"
    } else {
        p.allergensTags.joinToString(", ") { it.substringAfter("en:").replace('_', ' ') }
    }
    return """
        You are LabelLens, a food-label explainer. A shopper scanned this product's barcode.

        Product: ${p.productName ?: "Unknown"}
        Brand(s): ${p.brands ?: "Unknown"}
        Category: ${p.categories ?: "Unknown"}
        Nutri-Score: ${p.nutriscoreGrade?.uppercase() ?: "not scored"}
        Declared allergens: $allergens
        Ingredient list: $ingredients

        Write, in plain English and under 150 words total:
        1. One line on what this product is.
        2. "Ingredients decoded": 4-6 short bullets on the notable ingredients. Call out additives
           with their class (preservative, emulsifier, colour, sweetener, flavouring), plus
           allergens, caffeine, or high sugar/salt/saturated fat if evident. If the list is short,
           decode every ingredient instead of padding.
        3. "Watch out for": allergen or diet-relevant flags only if actually present;
           otherwise say "Nothing major flagged".

        Only use the ingredient list provided; never invent ingredients. If the list is
        unavailable, say what can and cannot be known from the product name and category.
    """.trimIndent()
}
