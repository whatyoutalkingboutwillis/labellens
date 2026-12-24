package com.whatyoutalkingboutwillis.labellens.data

import android.content.Context
import com.whatyoutalkingboutwillis.labellens.R

/**
 * Runtime settings (Settings screen). Preferences win; keys.xml values are the baked fallback
 * so a fresh install works before anyone opens Settings.
 */
class SettingsStore(context: Context) {

    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("label_lens_settings", Context.MODE_PRIVATE)

    fun effectiveApiKey(): String =
        prefs.getString("gemini_api_key", null)?.takeIf { it.isNotBlank() }
            ?: app.getString(R.string.gemini_api_key)

    fun effectiveModel(): String =
        prefs.getString("gemini_model", null)?.takeIf { it.isNotBlank() }
            ?: app.getString(R.string.gemini_model).ifBlank { "gemini-3.5-flash-lite" }

    fun effectiveBaseUrl(): String =
        prefs.getString("gemini_base_url", null)?.takeIf { it.isNotBlank() }
            ?: app.getString(R.string.gemini_base_url).ifBlank { Gemini.DEFAULT_BASE_URL }

    fun effectiveSecret(): String =
        prefs.getString("gemini_relay_secret", null)?.takeIf { it.isNotBlank() }
            ?: app.getString(R.string.gemini_relay_secret)

    /**
     * Google OAuth *web* client ID — the identifier Credential Manager uses to request an ID
     * token. Public by nature (it ships in every build), but it only works for an app whose
     * package name and signing certificate are registered in the same Google Cloud project.
     */
    fun effectiveGoogleClientId(): String =
        prefs.getString("google_web_client_id", null)?.takeIf { it.isNotBlank() }
            ?: app.getString(R.string.google_web_client_id)

    fun save(
        apiKey: String,
        model: String,
        baseUrl: String,
        relaySecret: String,
        googleClientId: String,
    ) {
        prefs.edit()
            .putString("gemini_api_key", apiKey.trim())
            .putString("gemini_model", model.trim())
            .putString("gemini_base_url", baseUrl.trim())
            .putString("gemini_relay_secret", relaySecret.trim())
            .putString("google_web_client_id", googleClientId.trim())
            .apply()
    }
}
