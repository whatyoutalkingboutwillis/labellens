package com.whatyoutalkingboutwillis.labellens.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import com.whatyoutalkingboutwillis.labellens.AppViewModel
import com.whatyoutalkingboutwillis.labellens.ScanState

@Composable
fun LabelLensApp(viewModel: AppViewModel = viewModel()) {
    val state by viewModel.state.collectAsState()
    val labelMode by viewModel.labelMode.collectAsState()

    BackHandler(enabled = state !is ScanState.Scanning) { viewModel.goBack() }

    AnimatedContent(
        targetState = state,
        contentKey = { screenKey(it) },
        transitionSpec = {
            fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(220))
        },
        label = "screens",
    ) { s ->
        when (s) {
            is ScanState.Scanning -> ScannerScreen(
                labelMode = labelMode,
                onLabelModeChange = viewModel::setLabelMode,
                onBarcode = viewModel::onBarcode,
                onLabelText = viewModel::labelScan,
                onOpenHistory = viewModel::openHistory,
                onOpenSettings = viewModel::openSettings,
                onOpenAccount = viewModel::openAccount,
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
                fromLabel = s.fromLabel,
                personalFlags = viewModel.personalFlagsFor(s.product),
                onHome = viewModel::backToScanner,
                onOpenHistory = viewModel::openHistory,
                onOpenSettings = viewModel::openSettings,
                onDone = viewModel::goBack,
            )

            is ScanState.NotFound -> StatusScreen(
                title = "Not in any product database",
                detail = "Barcode ${s.barcode} isn't in Open Food, Pet Food, Products or Beauty Facts yet.\n" +
                    "Check the digits, or read the label instead — point the camera at the " +
                    "ingredients and LabelLens will decode them from the photo.",
                showSpinner = false,
                actionLabel = "Read the label instead",
                onAction = viewModel::readLabelInstead,
                onRetry = viewModel::goBack,
                secondaryLabel = "Scan again",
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
                onRemove = viewModel::removeHistoryEntry,
                onUndoRemove = viewModel::undoRemoveHistoryEntry,
                onBack = viewModel::backToScanner,
            )

            is ScanState.Settings -> {
                val settings by viewModel.settingsState.collectAsState()
                SettingsScreen(
                    profileName = viewModel.profileName(),
                    profileDiets = viewModel.profileDiets(),
                    apiKey = settings.apiKey,
                    model = settings.model,
                    baseUrl = settings.baseUrl,
                    relaySecret = settings.relaySecret,
                    googleClientId = settings.googleClientId,
                    onSave = viewModel::saveSettings,
                    onSaveProfile = viewModel::saveProfile,
                    onClearHistory = viewModel::clearHistory,
                    onBack = viewModel::backToScanner,
                )
            }

            is ScanState.Account -> AccountScreen(
                profileName = viewModel.profileName(),
                profileDiets = viewModel.profileDiets(),
                scanCount = viewModel.historyEntries.collectAsState().value.size,
                clientId = viewModel.googleClientId(),
                signedInEmail = viewModel.signedInEmail(),
                onSignedIn = viewModel::onGoogleSignedIn,
                onSignOut = viewModel::signOutGoogle,
                onOpenSettings = viewModel::openSettings,
                onBack = viewModel::backToScanner,
            )
        }
    }
}

private fun screenKey(s: ScanState): String = when (s) {
    is ScanState.Scanning -> "scanning"
    is ScanState.Loading -> "loading"
    is ScanState.Result -> "result/${s.barcode}/${s.fromHistory}"
    is ScanState.NotFound -> "notfound/${s.barcode}"
    is ScanState.Failed -> "failed/${s.barcode}"
    is ScanState.Settings -> "settings"
    is ScanState.History -> "history"
    is ScanState.Account -> "account"
}

@Composable
private fun StatusScreen(
    title: String,
    detail: String,
    showSpinner: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
    onRetry: (() -> Unit)? = null,
    secondaryLabel: String = "Retry",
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
                        Text(secondaryLabel)
                    }
                }
                Button(onClick = onAction, modifier = Modifier.weight(1f)) {
                    Text(actionLabel)
                }
            }
        }
    }
}
