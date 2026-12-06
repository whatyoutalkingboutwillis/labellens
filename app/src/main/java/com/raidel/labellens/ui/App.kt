package com.raidel.labellens.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.raidel.labellens.AppViewModel
import com.raidel.labellens.ScanState

@Composable
fun LabelLensApp(viewModel: AppViewModel = viewModel()) {
    val state by viewModel.state.collectAsState()

    BackHandler(enabled = state !is ScanState.Scanning) { viewModel.goBack() }

    Crossfade(
        targetState = ScreenState(screenKey(state), state),
        animationSpec = tween(220),
        label = "screens",
    ) { target ->
        val s = target.state
        when (s) {
            is ScanState.Scanning -> ScannerScreen(
                onBarcode = viewModel::onBarcode,
                onOpenHistory = viewModel::openHistory,
            )

            is ScanState.Loading -> StatusScreen(
                title = "Looking up\u2026",
                detail = "Barcode ${s.barcode}",
                showSpinner = true,
                actionLabel = "Cancel",
                onAction = viewModel::goBack,
            )

            is ScanState.Result -> ResultScreen(
                barcode = s.barcode,
                product = s.product,
                ai = s.ai,
                source = s.source,
                fromHistory = s.fromHistory,
                onDone = viewModel::goBack,
            )

            is ScanState.NotFound -> StatusScreen(
                title = "Not in any product database",
                detail = "Barcode ${s.barcode} isn't in Open Food, Pet Food, Products or Beauty Facts yet.\n" +
                    "Check the digits or scan something else.",
                showSpinner = false,
                actionLabel = "Scan again",
                onAction = viewModel::goBack,
            )

            is ScanState.Failed -> StatusScreen(
                title = "Lookup failed",
                detail = s.message,
                showSpinner = false,
                actionLabel = "Scan again",
                onAction = viewModel::goBack,
                onRetry = { viewModel.retry(s.barcode) },
            )

            is ScanState.History -> HistoryScreen(
                entries = viewModel.historyEntries.collectAsState().value,
                onOpen = viewModel::openHistoryEntry,
                onBack = viewModel::backToScanner,
            )
        }
    }
}

/**
 * Crossfade target: equality is screen identity only, so an AI text update inside a
 * Result screen does not re-trigger the fade.
 */
private data class ScreenState(val key: String, val state: ScanState) {
    override fun equals(other: Any?): Boolean = other is ScreenState && other.key == key
    override fun hashCode(): Int = key.hashCode()
}

private fun screenKey(s: ScanState): String = when (s) {
    is ScanState.Scanning -> "scanning"
    is ScanState.Loading -> "loading"
    is ScanState.Result -> "result/${s.barcode}/${s.fromHistory}"
    is ScanState.NotFound -> "notfound/${s.barcode}"
    is ScanState.Failed -> "failed/${s.barcode}"
    is ScanState.History -> "history"
}

@Composable
private fun StatusScreen(
    title: String,
    detail: String,
    showSpinner: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
    onRetry: (() -> Unit)? = null,
) {
    Scaffold { inner ->
        Box(
            modifier = Modifier
                .padding(inner)
                .fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (showSpinner) {
                    CircularProgressIndicator(modifier = Modifier.size(48.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                onRetry?.let { retry ->
                    TextButton(onClick = retry, modifier = Modifier.weight(1f)) {
                        Text("Retry")
                    }
                }
                Button(onClick = onAction, modifier = Modifier.weight(1f)) {
                    Text(actionLabel)
                }
            }
        }
    }
}
