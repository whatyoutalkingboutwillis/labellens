package com.whatyoutalkingboutwillis.labellens.data

import android.content.Context

data class DietOption(val id: String, val label: String, val keywords: List<String>)

val DIET_OPTIONS = listOf(
    DietOption("nuts", "Nut-free", listOf("nut", "hazelnut", "almond", "cashew", "walnut", "pecan", "pistachio", "peanut", "macadamia")),
    DietOption("dairy", "Dairy-free", listOf("milk", "cream", "whey", "casein", "lactose", "butter", "cheese", "yogurt", "yoghurt")),
    DietOption("gluten", "Gluten-free", listOf("wheat", "barley", "rye", "gluten", "spelt", "semolina")),
    DietOption("egg", "Egg-free", listOf("egg", "albumin", "ovalbumin")),
    DietOption("soy", "Soy-free", listOf("soy", "soya", "soybean")),
    DietOption("vegan", "Vegan", listOf("milk", "cream", "whey", "casein", "lactose", "butter", "cheese", "yogurt", "yoghurt", "egg", "albumin", "gelatin", "honey", "e120")),
    DietOption("vegetarian", "Vegetarian", listOf("gelatin", "e120")),
)

/**
 * The local profile: name + diet preferences, stored on-device. Anonymous-first by design;
 * when real Google sign-in lands (OAuth client IDs from the owner's cloud console) this
 * becomes the payload that syncs.
 */
class ProfileStore(context: Context) {

    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("label_lens_profile", Context.MODE_PRIVATE)

    val isOnboarded: Boolean get() = prefs.getBoolean("onboarded", false)

    fun completeOnboarding() {
        prefs.edit().putBoolean("onboarded", true).apply()
    }

    fun name(): String = prefs.getString("name", null).orEmpty()

    fun diets(): Set<String> = prefs.getStringSet("diets", emptySet()) ?: emptySet()

    fun save(name: String, diets: Set<String>) {
        prefs.edit()
            .putString("name", name.trim())
            .putStringSet("diets", diets)
            .putBoolean("onboarded", true)
            .apply()
    }

    // --- Google account (identity only for now; sync is the next step) ---

    fun signedInEmail(): String? = prefs.getString("google_email", null)?.takeIf { it.isNotBlank() }

    /** Google's stable subject id — the key a future sync backend would store history under. */
    fun signedInSub(): String? = prefs.getString("google_sub", null)?.takeIf { it.isNotBlank() }

    fun setSignedIn(email: String, sub: String?) {
        prefs.edit()
            .putString("google_email", email.trim())
            .putString("google_sub", sub?.trim())
            .apply()
    }

    fun signOut() {
        prefs.edit().remove("google_email").remove("google_sub").apply()
    }

    /** Personal warnings: selected diets matched against the ingredient text. */
    fun personalizedFlags(p: OffProduct): List<String> {
        val selected = diets()
        if (selected.isEmpty()) return emptyList()
        val hay = ((p.ingredientsText ?: "") + " " + p.allergensTags.joinToString(" ")).lowercase()
        if (hay.isBlank()) return emptyList()
        return DIET_OPTIONS.filter { it.id in selected }.mapNotNull { opt ->
            opt.keywords.firstOrNull { hay.contains(it) }?.let { match ->
                "Matched your ${opt.label} preference: \u201C$match\u201D"
            }
        }
    }
}
