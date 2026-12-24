package com.whatyoutalkingboutwillis.labellens.ui

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.whatyoutalkingboutwillis.labellens.scan.BarcodeAnalyzer
import com.whatyoutalkingboutwillis.labellens.scan.LabelTextAnalyzer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

private const val TAG = "LabelLens"

@Composable
fun ScannerScreen(
    labelMode: Boolean,
    onLabelModeChange: (Boolean) -> Unit,
    onBarcode: (String) -> Unit,
    onLabelText: (String) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAccount: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var labelText by remember { mutableStateOf("") }
    val labelAnalyzer = remember {
        LabelTextAnalyzer { text -> if (text.length > labelText.length) labelText = text }
    }
    LaunchedEffect(labelMode) { labelText = "" }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    val executor = remember { Executors.newSingleThreadExecutor() }
    val previewView = remember { PreviewView(context) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        if (hasCameraPermission) {
            AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

            LaunchedEffect(previewView, labelMode) {
                val provider = withContext(Dispatchers.IO) {
                    ProcessCameraProvider.getInstance(context).get()
                }

                // CameraX can resolve init before its camera registry populates;
                // a bind against an empty list throws. Retry with backoff instead of crashing.
                var bound = false
                var attempts = 0
                while (!bound && attempts < 10) {
                    attempts++
                    val cameras = provider.availableCameraInfos.size
                    Log.i(TAG, "Camera bind attempt $attempts, cameras available: $cameras")
                    if (cameras == 0) {
                        delay(400)
                        continue
                    }
                    try {
                        val preview = Preview.Builder().build()
                        preview.setSurfaceProvider(previewView.surfaceProvider)

                        val analysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                        analysis.setAnalyzer(
                            executor,
                            if (labelMode) labelAnalyzer else BarcodeAnalyzer(onBarcode)
                        )

                        provider.unbindAll()
                        provider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            analysis
                        )
                        bound = true
                    } catch (e: IllegalArgumentException) {
                        Log.w(TAG, "Camera bind failed: ${e.message}")
                        delay(400)
                    }
                }
                if (!bound) cameraError = "No camera available. Try reopening the app."
            }

            DisposableEffect(Unit) {
                onDispose {
                    runCatching {
                        ProcessCameraProvider.getInstance(context).get().unbindAll()
                    }
                    labelAnalyzer.close()
                    executor.shutdown()
                }
            }

            // Dimmed surroundings with a scan window and animated corner brackets.
            val pulse by rememberInfiniteTransition(label = "scanPulse").animateFloat(
                initialValue = 0.35f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(850), RepeatMode.Reverse),
                label = "pulse"
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                val frameW = size.width * 0.86f
                val frameH = minOf(frameW * 0.62f, size.height * 0.42f)
                val left = (size.width - frameW) / 2
                val top = (size.height - frameH) / 2
                val radius = 24.dp.toPx()

                val window = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(Rect(0f, 0f, size.width, size.height))
                    addRoundRect(
                        RoundRect(left, top, left + frameW, top + frameH, CornerRadius(radius, radius))
                    )
                }
                drawPath(window, color = Color.Black.copy(alpha = 0.45f))

                val bracketLen = 26.dp.toPx()
                val stroke = 3.5.dp.toPx()
                val bracket = Color.White.copy(alpha = 0.25f + 0.65f * pulse)
                val cap = StrokeCap.Round

                drawLine(bracket, Offset(left, top), Offset(left + bracketLen, top), stroke, cap = cap)
                drawLine(bracket, Offset(left, top), Offset(left, top + bracketLen), stroke, cap = cap)
                drawLine(bracket, Offset(left + frameW, top), Offset(left + frameW - bracketLen, top), stroke, cap = cap)
                drawLine(bracket, Offset(left + frameW, top), Offset(left + frameW, top + bracketLen), stroke, cap = cap)
                drawLine(bracket, Offset(left, top + frameH), Offset(left + bracketLen, top + frameH), stroke, cap = cap)
                drawLine(bracket, Offset(left, top + frameH), Offset(left, top + frameH - bracketLen), stroke, cap = cap)
                drawLine(bracket, Offset(left + frameW, top + frameH), Offset(left + frameW - bracketLen, top + frameH), stroke, cap = cap)
                drawLine(bracket, Offset(left + frameW, top + frameH), Offset(left + frameW, top + frameH - bracketLen), stroke, cap = cap)
            }

            Text(
                text = if (labelMode) "Point at the ingredients list" else "Point at a product barcode",
                color = Color.White,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = 200.dp)
            )
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    "Camera access is needed to scan barcodes.",
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center
                )
                Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                    Text("Grant camera access")
                }
            }
        }

        ScannerHeader(onOpenHistory, onOpenSettings, onOpenAccount)

        cameraError?.takeIf { !hasCameraPermission }?.let { msg ->
            Surface(
                modifier = Modifier.align(Alignment.Center),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer
            ) {
                Text(
                    msg,
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .systemBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ModeToggle(labelMode, onLabelModeChange)
            if (labelMode) {
                LabelCaptureCard(
                    text = labelText,
                    onClear = { labelText = "" },
                    onUse = onLabelText
                )
            } else {
                ManualBarcodeEntry(onLookup = onBarcode)
            }
        }
    }
}

/** Barcode vs label-photo mode. */
@Composable
private fun ModeToggle(labelMode: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.padding(bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ModeChip("Barcode", !labelMode) { onChange(false) }
        ModeChip("Label text", labelMode) { onChange(true) }
    }
}

@Composable
private fun ModeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (selected) Color.White else Color.Black.copy(alpha = 0.5f)
    ) {
        Text(
            label,
            color = if (selected) Color.Black else Color.White,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
        )
    }
}

/**
 * Live OCR readout: shows what has been recognised so far and lets the user hand the text
 * to the AI. The readout is a preview, not a transcript — the user re-aims if it looks thin.
 */
@Composable
private fun LabelCaptureCard(text: String, onClear: () -> Unit, onUse: (String) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                if (text.isEmpty()) "Reading the label…" else "Text found — ${text.lines().size} lines",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text.take(180).ifEmpty { "Hold steady over the ingredients or nutrition panel." } +
                    if (text.length > 180) "…" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onClear, enabled = text.isNotEmpty()) {
                    Text("Clear")
                }
                Button(
                    onClick = { onUse(text) },
                    enabled = text.length >= 12,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Decode this label")
                }
            }
        }
    }
}

@Composable
private fun ScannerHeader(
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAccount: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .systemBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "LabelLens",
            color = Color.White,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.weight(1f))
        HeaderIconButton(Icons.Filled.Person, "Account", onOpenAccount)
        Spacer(Modifier.width(10.dp))
        HeaderIconButton(Icons.Filled.History, "History", onOpenHistory)
        Spacer(Modifier.width(10.dp))
        HeaderIconButton(Icons.Filled.Settings, "Settings", onOpenSettings)
    }
}

@Composable
private fun HeaderIconButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.45f)
    ) {
        Box(modifier = Modifier.padding(10.dp)) {
            Icon(icon, contentDescription = description, tint = Color.White)
        }
    }
}

@Composable
private fun ManualBarcodeEntry(onLookup: (String) -> Unit, modifier: Modifier = Modifier) {
    var code by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = code,
                onValueChange = {
                    code = it.filter(Char::isDigit).take(14)
                    isError = false
                },
                label = { Text("Barcode digits") },
                isError = isError,
                supportingText = if (isError) {
                    { Text("Enter 8-14 digits") }
                } else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    if (code.length in 8..14) {
                        onLookup(code)
                    } else {
                        isError = true
                    }
                }
            ) {
                Text("Look up")
            }
        }
    }
}
