package com.raidel.labellens

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.raidel.labellens.data.AiResult
import com.raidel.labellens.data.Gemini
import com.raidel.labellens.data.OffProduct
import com.raidel.labellens.data.OffResult
import com.raidel.labellens.data.ProductLookup
import com.raidel.labellens.data.ScanHistoryEntry
import com.raidel.labellens.data.ScanHistoryStore
import com.raidel.labellens.data.buildProductPrompt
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
    ) : ScanState
    data class NotFound(val barcode: String) : ScanState
    data class Failed(val barcode: String, val message: String) : ScanState
    data object History : ScanState
}

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val geminiKey: String = app.getString(R.string.gemini_api_key)
    private val geminiModel: String = app.getString(R.string.gemini_model)
    private val geminiBase: String =
        app.getString(R.string.gemini_base_url).ifBlank { Gemini.DEFAULT_BASE_URL }
    private val geminiSecret: String = app.getString(R.string.gemini_relay_secret)

    private val historyStore = ScanHistoryStore(app)

    private val _state = MutableStateFlow<ScanState>(ScanState.Scanning)
    val state: StateFlow<ScanState> = _state.asStateFlow()

    private val _historyEntries = MutableStateFlow<List<ScanHistoryEntry>>(emptyList())
    val historyEntries: StateFlow<List<ScanHistoryEntry>> = _historyEntries.asStateFlow()

    /** Fires repeatedly while a code is in view; only the first hit per idle state acts. */
    fun onBarcode(barcode: String) {
        when (_state.value) {
            is ScanState.Loading, is ScanState.Result,
            is ScanState.NotFound, is ScanState.Failed, is ScanState.History -> return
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

    /** Back from wherever: a history detail returns to history, anything else to the scanner. */
    fun goBack() {
        _state.value = when (val s = _state.value) {
            is ScanState.Result -> if (s.fromHistory) ScanState.History else ScanState.Scanning
            else -> ScanState.Scanning
        }
    }

    fun retry(barcode: String) = lookup(barcode)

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
                                geminiBase, geminiModel, geminiKey,
                                buildProductPrompt(off.product), geminiSecret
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
