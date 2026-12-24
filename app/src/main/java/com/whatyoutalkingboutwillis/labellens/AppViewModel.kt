package com.whatyoutalkingboutwillis.labellens

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.whatyoutalkingboutwillis.labellens.data.AiResult
import com.whatyoutalkingboutwillis.labellens.data.Gemini
import com.whatyoutalkingboutwillis.labellens.data.OffProduct
import com.whatyoutalkingboutwillis.labellens.data.OffResult
import com.whatyoutalkingboutwillis.labellens.data.ProductLookup
import com.whatyoutalkingboutwillis.labellens.data.ProfileStore
import com.whatyoutalkingboutwillis.labellens.data.ScanHistoryEntry
import com.whatyoutalkingboutwillis.labellens.data.ScanHistoryStore
import com.whatyoutalkingboutwillis.labellens.data.SettingsStore
import com.whatyoutalkingboutwillis.labellens.data.buildLabelPrompt
import com.whatyoutalkingboutwillis.labellens.data.buildProductPrompt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface ScanState {
    data object Scanning : ScanState
    data class Loading(val barcode: String) : ScanState
    data class Result(
        val barcode: String,
        val product: OffProduct,
        val ai: AiResult,
        val source: String = "",
        val fromHistory: Boolean = false,
        val fromLabel: Boolean = false,
    ) : ScanState
    data class NotFound(val barcode: String) : ScanState
    data class Failed(val barcode: String, val message: String) : ScanState
    data object Settings : ScanState
    data object History : ScanState
    data object Account : ScanState
}

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val settingsStore = SettingsStore(app)
    private val profileStore = ProfileStore(app)
    private val historyStore = ScanHistoryStore(app)

    data class SettingsState(
        val apiKey: String,
        val model: String,
        val baseUrl: String,
        val relaySecret: String,
        val googleClientId: String,
    )

    private fun loadSettings() = SettingsState(
        apiKey = settingsStore.effectiveApiKey(),
        model = settingsStore.effectiveModel(),
        baseUrl = settingsStore.effectiveBaseUrl(),
        relaySecret = settingsStore.effectiveSecret(),
        googleClientId = settingsStore.effectiveGoogleClientId(),
    )

    private val _settings = MutableStateFlow(loadSettings())
    val settingsState: StateFlow<SettingsState> = _settings.asStateFlow()

    private val _state = MutableStateFlow<ScanState>(ScanState.Scanning)
    val state: StateFlow<ScanState> = _state.asStateFlow()

    private val _historyEntries = MutableStateFlow<List<ScanHistoryEntry>>(emptyList())
    val historyEntries: StateFlow<List<ScanHistoryEntry>> = _historyEntries.asStateFlow()

    /** Scanner is in label-photo mode (OCR) rather than barcode mode. */
    private val _labelMode = MutableStateFlow(false)
    val labelMode: StateFlow<Boolean> = _labelMode.asStateFlow()

    fun setLabelMode(on: Boolean) {
        _labelMode.value = on
    }

    /**
     * Label-photo path: no database record is needed. OCR text read on-device goes straight
     * to the AI, so a product the databases have never heard of still gets an answer.
     */
    fun labelScan(labelText: String) {
        val text = labelText.trim()
        if (text.length < 12) return
        val id = "label-${System.currentTimeMillis()}"
        val source = "Label photo (on-device OCR)"
        val product = OffProduct(
            productName = "Label photo scan",
            ingredientsText = text,
        )
        _state.value = ScanState.Result(
            barcode = id,
            product = product,
            ai = AiResult.Pending,
            source = source,
            fromLabel = true,
        )
        val entry = ScanHistoryEntry(id, System.currentTimeMillis(), source, product)
        viewModelScope.launch {
            historyStore.record(entry)
            val ai = withContext(Dispatchers.IO) {
                Gemini.stream(
                    settingsStore.effectiveBaseUrl(),
                    settingsStore.effectiveModel(),
                    settingsStore.effectiveApiKey(),
                    buildLabelPrompt(text),
                    settingsStore.effectiveSecret()
                ) { partial -> updateAi(id, AiResult.Streaming(partial)) }
            }
            updateAi(id, ai)
            if (ai is AiResult.Ok) {
                historyStore.record(entry.copy(aiText = ai.text))
            }
        }
    }

    /** Fires repeatedly while a code is in view; only the first hit per idle state acts. */
    fun onBarcode(barcode: String) {
        when (_state.value) {
            is ScanState.Loading, is ScanState.Result, is ScanState.NotFound,
            is ScanState.Failed, is ScanState.Settings, is ScanState.History,
            is ScanState.Account -> return
            is ScanState.Scanning -> lookup(barcode)
        }
    }

    fun openHistory() {
        refreshHistory()
        _state.value = ScanState.History
    }

    fun refreshHistory() {
        viewModelScope.launch { _historyEntries.value = historyStore.all() }
    }

    fun openHistoryEntry(entry: ScanHistoryEntry) {
        val ai = entry.aiText?.let { AiResult.Ok(it) } ?: AiResult.Unavailable("not decoded yet")
        _state.value = ScanState.Result(entry.barcode, entry.product, ai, entry.source, fromHistory = true)
    }

    fun backToScanner() {
        _state.value = ScanState.Scanning
    }

    /** From the "not found" dead-end: jump into label-photo mode so the scan isn't a loss. */
    fun readLabelInstead() {
        _labelMode.value = true
        _state.value = ScanState.Scanning
    }

    /** Back from wherever: a history detail returns to history, anything else to the scanner. */
    fun goBack() {
        _state.value = when (val s = _state.value) {
            is ScanState.Result -> if (s.fromHistory) ScanState.History else ScanState.Scanning
            else -> ScanState.Scanning
        }
    }
    fun retry(barcode: String) = lookup(barcode)

    fun openSettings() {
        _settings.value = loadSettings()
        _state.value = ScanState.Settings
    }

    fun openAccount() {
        refreshHistory()
        _state.value = ScanState.Account
    }

    fun signedInEmail(): String? = profileStore.signedInEmail()

    fun googleClientId(): String = settingsStore.effectiveGoogleClientId()

    fun onGoogleSignedIn(email: String, sub: String?) = profileStore.setSignedIn(email, sub)

    fun signOutGoogle() = profileStore.signOut()

    fun saveSettings(
        apiKey: String,
        model: String,
        baseUrl: String,
        relaySecret: String,
        googleClientId: String,
    ) {
        settingsStore.save(apiKey, model, baseUrl, relaySecret, googleClientId)
        _settings.value = loadSettings()
    }

    fun clearHistory() {
        viewModelScope.launch {
            historyStore.clear()
            _historyEntries.value = emptyList()
        }
    }

    fun removeHistoryEntry(entry: ScanHistoryEntry) {
        viewModelScope.launch {
            historyStore.remove(entry.barcode)
            refreshHistory()
        }
    }

    fun undoRemoveHistoryEntry(entry: ScanHistoryEntry) {
        viewModelScope.launch {
            historyStore.record(entry)
            refreshHistory()
        }
    }

    fun personalFlagsFor(p: OffProduct): List<String> = profileStore.personalizedFlags(p)

    fun profileName(): String = profileStore.name()

    fun profileDiets(): Set<String> = profileStore.diets()

    fun saveProfile(name: String, diets: Set<String>) = profileStore.save(name, diets)

    /** Safe from any thread; only live results for this barcode are updated. */
    private fun updateAi(barcode: String, ai: AiResult) {
        val current = _state.value
        if (current is ScanState.Result && current.barcode == barcode && !current.fromHistory) {
            _state.value = current.copy(ai = ai)
        }
    }

    private fun lookup(barcode: String) {
        _state.value = ScanState.Loading(barcode)
        viewModelScope.launch {
            when (val off = withContext(Dispatchers.IO) { ProductLookup.lookup(barcode) }) {
                is OffResult.Found -> {
                    // Product first — never make the user wait on the AI round-trip.
                    _state.value = ScanState.Result(barcode, off.product, AiResult.Pending, off.source)
                    val entry = ScanHistoryEntry(
                        barcode, System.currentTimeMillis(), off.source, off.product
                    )
                    historyStore.record(entry)
                    viewModelScope.launch {
                        val ai = withContext(Dispatchers.IO) {
                            Gemini.stream(
                                settingsStore.effectiveBaseUrl(),
                                settingsStore.effectiveModel(),
                                settingsStore.effectiveApiKey(),
                                buildProductPrompt(off.product),
                                settingsStore.effectiveSecret()
                            ) { partial -> updateAi(barcode, AiResult.Streaming(partial)) }
                        }
                        updateAi(barcode, ai)
                        if (ai is AiResult.Ok) {
                            historyStore.record(entry.copy(aiText = ai.text))
                        }
                    }
                }
                is OffResult.NotFound -> _state.value = ScanState.NotFound(barcode)
                is OffResult.Error -> _state.value = ScanState.Failed(barcode, off.message)
            }
        }
    }
}
