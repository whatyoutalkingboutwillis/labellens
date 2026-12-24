package com.whatyoutalkingboutwillis.labellens.data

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
    data class Streaming(val partial: String) : AiResult
    data class Ok(val text: String) : AiResult
    data class Unavailable(val reason: String) : AiResult
}

object Gemini {

    /** Set `gemini_base_url` in keys.xml to route through a relay (e.g. a Cloudflare Worker). */
    const val DEFAULT_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }
    private val JSON_MEDIA_TYPE = "application/json".toMediaType()

    /**
     * Streams the breakdown via `:streamGenerateContent?alt=sse`, calling [onPartial] with the
     * accumulated text as tokens arrive. Streaming keeps data flowing, which matters on relays
     * that cap long single responses. Falls back to Ok(partial) if the stream dies mid-answer.
     */
    fun stream(
        baseUrl: String,
        model: String,
        key: String,
        prompt: String,
        secret: String,
        onPartial: (String) -> Unit,
    ): AiResult {
        if (key.isBlank()) return AiResult.Unavailable("no API key configured")
        val payload = json.encodeToString(
            GReq.serializer(),
            GReq(listOf(GContent(listOf(GPart(prompt)))))
        )
        val builder = Request.Builder()
            .url("${baseUrl.trimEnd('/')}/$model:streamGenerateContent?alt=sse")
            .header("x-goog-api-key", key)
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
        if (secret.isNotBlank()) builder.header("x-relay-secret", secret)
        val request = builder.build()

        val accumulated = StringBuilder()
        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return AiResult.Unavailable("Gemini HTTP ${response.code}")
                }
                val source = response.body.source()
                while (true) {
                    val line = source.readUtf8Line() ?: break
                    if (!line.startsWith("data: ")) continue
                    val data = line.removePrefix("data: ").trim()
                    if (data.isEmpty() || data == "[DONE]") continue
                    val chunk = runCatching {
                        json.decodeFromString(GResp.serializer(), data)
                    }.getOrNull() ?: continue
                    val delta = chunk.candidates.firstOrNull()?.content?.parts
                        ?.mapNotNull { it.text }
                        ?.joinToString("")
                        .orEmpty()
                    if (delta.isNotEmpty()) {
                        accumulated.append(delta)
                        onPartial(accumulated.toString())
                    }
                }
            }
            val full = accumulated.toString().trim()
            if (full.isNotBlank()) AiResult.Ok(full) else AiResult.Unavailable("no response text")
        } catch (e: Exception) {
            val partial = accumulated.toString().trim()
            if (partial.isNotBlank()) AiResult.Ok(partial)
            else AiResult.Unavailable(e.message ?: "network error")
        }
    }

    /** Two attempts with a generous read window: relayed generations can take tens of seconds. */
    fun explain(baseUrl: String, model: String, key: String, prompt: String, secret: String = ""): AiResult {
        if (key.isBlank()) return AiResult.Unavailable("no API key configured")
        var last: AiResult = AiResult.Unavailable("unreachable")
        repeat(2) {
            last = postGenerate(baseUrl, model, key, prompt, secret)
            if (last is AiResult.Ok) return last
        }
        return last
    }

    private fun postGenerate(
        baseUrl: String,
        model: String,
        key: String,
        prompt: String,
        secret: String,
    ): AiResult {
        val payload = json.encodeToString(
            GReq.serializer(),
            GReq(listOf(GContent(listOf(GPart(prompt)))))
        )
        val builder = Request.Builder()
            .url("${baseUrl.trimEnd('/')}/$model:generateContent")
            .header("x-goog-api-key", key)
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
        if (secret.isNotBlank()) builder.header("x-relay-secret", secret)
        val request = builder.build()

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
    val additives = if (p.additivesTags.isEmpty()) {
        "none listed"
    } else {
        p.additivesTags.joinToString(", ") { it.substringAfter("en:").uppercase() }
    }
    return """
        You are LabelLens, a food-label explainer. A shopper scanned this product's barcode
        and wants a thorough, plain-English walkthrough of what they'd be eating or using.

        Product: ${p.productName ?: "Unknown"}
        Brand(s): ${p.brands ?: "Unknown"}
        Category: ${p.categories ?: "Unknown"}
        Size: ${p.quantity ?: "unknown"}
        Nutri-Score: ${p.nutriscoreGrade?.uppercase() ?: "not scored"}
        Declared allergens: $allergens
        Additive codes in the ingredient list: $additives
        Serving size: ${p.servingSize ?: "not stated"}
        Nutrition per serving: ${
            if (hasServingData(p)) nutritionPills(p).joinToString(" · ") else "not available"
        }
        Nutrition per 100 g: ${buildNutritionLine(p.nutriments)}
        Ingredient list: $ingredients

        Write the following sections in plain English, ~300 words max:
        1. "What this is" — 1-2 lines.
        2. "Ingredients decoded" — the heart of the answer: one bullet per notable ingredient
           explaining what it does (preservative, emulsifier, sweetener, colour, flavouring,
           thickener, nutrient, etc.), decoding every additive code by its common name and
           class. Group trivial items (water, salt, sugar) into one line.
        3. "Nutrition snapshot" — quote the PER-SERVING values when they are given (they match
           what is printed on the package); use the per-100 g values only for the daily
           reference comparison (2000 kcal, 50 g sugar, 6 g salt, 20 g saturated fat). Skip
           this section entirely if no nutrition data exists.
        4. "Watch out for" — allergens and diet-relevant flags (vegetarian/vegan issues like
           gelatin, E120, rennet; caffeine; alcohol), or "Nothing major flagged".
        5. "Bottom line" — one honest sentence. Be factual and calm: flag genuinely concerning
           items, never fear-monger about normal ingredients.

        Only use the ingredient list provided; never invent ingredients. If the list is
        unavailable, say what can and cannot be known from the name, category and nutrition.
    """.trimIndent()
}

/**
 * Prompt for the label-photo path: no database record exists, so the OCR text read
 * on-device is the only source. Garbled OCR is expected — the model is told to say so
 * rather than guess.
 */
fun buildLabelPrompt(labelText: String): String = """
    You are a food-label analyst. The user photographed a product label and the text below
    was read on-device by OCR, so it may contain recognition errors, merged words or stray
    characters.

    Text read from the label:
    $labelText

    Write the following sections in plain English, ~300 words max:
    1. "What this is" — identify the product and its category from the label text, 1-2 lines.
    2. "Ingredients decoded" — the heart of the answer: one bullet per notable ingredient
       explaining what it does (preservative, emulsifier, sweetener, colour, flavouring,
       thickener, nutrient, etc.), decoding every additive code by its common name and class.
       Group trivial items (water, salt, sugar) into one line. If the OCR text contains no
       ingredient list, say so plainly instead of inventing one.
    3. "Nutrition snapshot" — only if the label text contains nutrition numbers; quote them
       and note they are per serving if the label says so.
    4. "Watch out for" — allergens and diet-relevant flags (gelatin, E120, rennet, caffeine,
       alcohol), or "Nothing major flagged".
    5. "Bottom line" — one honest sentence.

    Only use the text above; never invent ingredients or numbers. Where the OCR is garbled,
    say which parts are unclear rather than guessing at them.
""".trimIndent()

/** True when the record carries per-serving nutrition (which matches the package label). */
internal fun hasServingData(p: OffProduct): Boolean {
    val n = p.nutriments ?: return false
    return listOf(
        n.energyKcalServing, n.sugarsServing, n.saltServing, n.saturatedFatServing,
        n.carbohydratesServing, n.proteinsServing, n.fiberServing, n.fatServing,
    ).any { it != null }
}

internal fun nutritionPills100(n: Nutriments?): List<String> {
    if (n == null) return emptyList()
    return buildList {
        n.energyKcal100g?.let { add("energy ${fmt(it)} kcal") }
        n.sugars100g?.let { add("sugars ${fmt(it)} g") }
        n.salt100g?.let { add("salt ${fmt(it)} g") }
        n.saturatedFat100g?.let { add("saturated fat ${fmt(it)} g") }
        n.carbohydrates100g?.let { add("carbs ${fmt(it)} g") }
        n.proteins100g?.let { add("protein ${fmt(it)} g") }
        n.fiber100g?.let { add("fibre ${fmt(it)} g") }
        n.fat100g?.let { add("fat ${fmt(it)} g") }
    }
}

/**
 * Pills show per-serving values when the record has them — those are the numbers printed
 * on the package, and for tiny servings (a 6 g coffee stick!) per-100g figures read like
 * nonsense ("333 kcal"). Nutrients without a serving value are omitted rather than mixed
 * units. Falls back to per-100g when the record has no serving data at all.
 */
internal fun nutritionPills(p: OffProduct): List<String> {
    if (!hasServingData(p)) return nutritionPills100(p.nutriments)
    val n = p.nutriments ?: return emptyList()
    return buildList {
        n.energyKcalServing?.let { add("energy ${fmt(it)} kcal") }
        n.sugarsServing?.let { add("sugars ${fmt(it)} g") }
        n.saltServing?.let { add("salt ${fmt(it)} g") }
        n.saturatedFatServing?.let { add("saturated fat ${fmt(it)} g") }
        n.carbohydratesServing?.let { add("carbs ${fmt(it)} g") }
        n.proteinsServing?.let { add("protein ${fmt(it)} g") }
        n.fiberServing?.let { add("fibre ${fmt(it)} g") }
        n.fatServing?.let { add("fat ${fmt(it)} g") }
    }
}

private fun buildNutritionLine(n: Nutriments?): String =
    nutritionPills100(n).takeIf { it.isNotEmpty() }?.joinToString(" · ") ?: "not available"
