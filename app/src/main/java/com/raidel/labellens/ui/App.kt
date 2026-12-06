package com.raidel.labellens.ui

import androidx.activity.compose.BackHandler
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

    BackHandler(enabled = state !is ScanState.Scanning) { viewModel.backToScanner() }

    when (val s = state) {
        is ScanState.Scanning -> ScannerScreen(onBarcode = viewModel::onBarcode)

        is ScanState.Loading -> StatusScreen(
            title = "Looking up\u2026",
            detail = "Barcode ${s.barcode}",
            showSpinner = true,
            onScanAgain = viewModel::backToScanner
        )

        is ScanState.Result -> ResultScreen(
            barcode = s.barcode,
            product = s.product,
            ai = s.ai,
            onScanAgain = viewModel::backToScanner
        )

        is ScanState.NotFound -> StatusScreen(
            title = "Not in the food database",
            detail = "Barcode ${s.barcode} isn't in Open Food Facts yet.\nCheck the digits or scan something else.",
            showSpinner = false,
            onScanAgain = viewModel::backToScanner
        )

        is ScanState.Failed -> StatusScreen(
            title = "Lookup failed",
            detail = s.message,
            showSpinner = false,
            onScanAgain = viewModel::backToScanner,
            onRetry = { viewModel.retry(s.barcode) }
        )
    }
}

@Composable
private fun StatusScreen(
    title: String,
    detail: String,
    showSpinner: Boolean,
    onScanAgain: () -> Unit,
    onRetry: (() -> Unit)? = null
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
                Button(
                    onClick = onScanAgain,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = if (onRetry != null) 0.dp else 0.dp)
                ) {
                    Text("Scan again")
                }
            }
        }
    }
}
