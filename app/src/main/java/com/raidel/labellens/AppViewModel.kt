package com.raidel.labellens

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.raidel.labellens.data.AiResult
import com.raidel.labellens.data.Gemini
import com.raidel.labellens.data.OffProduct
import com.raidel.labellens.data.OffResult
import com.raidel.labellens.data.OpenFoodFacts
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
    data class Result(val barcode: String, val product: OffProduct, val ai: AiResult) : ScanState
    data class NotFound(val barcode: String) : ScanState
    data class Failed(val barcode: String, val message: String) : ScanState
}

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val geminiKey: String = app.getString(R.string.gemini_api_key)
    private val geminiModel: String = app.getString(R.string.gemini_model)

    private val _state = MutableStateFlow<ScanState>(ScanState.Scanning)
    val state: StateFlow<ScanState> = _state.asStateFlow()

    /** Fires repeatedly while a code is in view; only the first hit per idle state acts. */
    fun onBarcode(barcode: String) {
        when (_state.value) {
            is ScanState.Loading -> return
            is ScanState.Result, is ScanState.NotFound, is ScanState.Failed -> return
            is ScanState.Scanning -> lookup(barcode)
        }
    }

    fun retry(barcode: String) = lookup(barcode)

    fun backToScanner() {
        _state.value = ScanState.Scanning
    }

    private fun lookup(barcode: String) {
        _state.value = ScanState.Loading(barcode)
        viewModelScope.launch {
            when (val off = withContext(Dispatchers.IO) { OpenFoodFacts.lookup(barcode) }) {
                is OffResult.Found -> {
                    // Product first — never make the user wait on the AI round-trip.
                    _state.value = ScanState.Result(barcode, off.product, AiResult.Pending)
                    viewModelScope.launch {
                        val ai = withContext(Dispatchers.IO) {
                            Gemini.explain(geminiModel, geminiKey, buildProductPrompt(off.product))
                        }
                        val current = _state.value
                        if (current is ScanState.Result && current.barcode == barcode) {
                            _state.value = current.copy(ai = ai)
                        }
                    }
                }
                is OffResult.NotFound -> _state.value = ScanState.NotFound(barcode)
                is OffResult.Error -> _state.value = ScanState.Failed(barcode, off.message)
            }
        }
    }
}
