@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)

package com.whatyoutalkingboutwillis.labellens.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.whatyoutalkingboutwillis.labellens.data.AiResult
import com.whatyoutalkingboutwillis.labellens.data.OffProduct
import com.whatyoutalkingboutwillis.labellens.data.computeLensScore
import com.whatyoutalkingboutwillis.labellens.data.nutritionFlags
import com.whatyoutalkingboutwillis.labellens.data.hasServingData
import com.whatyoutalkingboutwillis.labellens.data.nutritionPills
import com.whatyoutalkingboutwillis.labellens.data.prettyTag
import com.whatyoutalkingboutwillis.labellens.data.verdictFor

@Composable
fun ResultScreen(
    barcode: String,
    product: OffProduct,
    ai: AiResult,
    source: String,
    fromHistory: Boolean,
    fromLabel: Boolean = false,
    personalFlags: List<String> = emptyList(),
    onHome: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onDone: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Product") },
                navigationIcon = {
                    IconButton(onClick = onHome) {
                        Icon(Icons.Filled.Home, contentDescription = "Home")
                    }
                },
                actions = {
                    IconButton(onClick = onOpenHistory) {
                        Icon(Icons.Filled.History, contentDescription = "History")
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "Settings")
                    }
                }
            )
        }
    ) { inner ->
        Column(
            modifier = Modifier
                .padding(inner)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero image — full width, big enough to read the label; pinch to zoom.
            // Label scans have no database photo, so this is skipped.
            if (!fromLabel) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ZoomableProductImage(
                        model = product.imageFrontUrl ?: product.imageFrontSmallUrl
                    )
                }
            }

            Text(
                text = product.productName?.takeIf { it.isNotBlank() } ?: "Unknown product",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = listOfNotNull(
                    product.brands?.takeIf { it.isNotBlank() },
                    source.takeIf { it.isNotBlank() },
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // What the OCR actually read — shown first so the user can sanity-check it.
            if (fromLabel) {
                SectionCard(title = "Read from the label") {
                    SelectionContainer {
                        Text(
                            product.ingredientsText.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            val officialVerdict = verdictFor(product.nutriscoreGrade)
            val lensScore = if (officialVerdict == null) computeLensScore(product) else null
            val verdict = officialVerdict ?: lensScore?.verdict
            if (!fromLabel) Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (verdict != null) {
                    if (officialVerdict != null) {
                        NutriScoreBadge(product.nutriscoreGrade)
                        Text("Nutri-Score", style = MaterialTheme.typography.labelLarge)
                    } else {
                        lensScore?.let { ScoreRing(it.value, it.verdict.color) }
                        Text("LensScore", style = MaterialTheme.typography.labelLarge)
                    }
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(verdict.color, CircleShape)
                    )
                    Text(
                        verdict.word,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                product.quantity?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        if (verdict != null) "· $it" else it,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            if (officialVerdict == null && lensScore != null) {
                Text(
                    "No official Nutri-Score for this product — score computed from its " +
                        "nutrition facts and additives.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Quick take — personal flags first (your profile), then the Yuka-style
            // reassure-first facts, all instantly scannable.
            val flags = nutritionFlags(product)
            if (!fromLabel && (personalFlags.isNotEmpty() || flags.isNotEmpty())) {
                SectionCard(title = "Quick take") {
                    personalFlags.forEach { text ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Filled.Person,
                                contentDescription = null,
                                tint = Color(0xFFB91C1C),
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    flags.forEach { (positive, text) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                if (positive) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                contentDescription = null,
                                tint = if (positive) Color(0xFF038141) else Color(0xFFEE8100),
                                modifier = Modifier.size(20.dp)
                            )
                            Text(text, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            // AI breakdown — white card, black text: label-paper look, max contrast
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color.White,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color.Black)
                        Text(
                            "AI breakdown",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.Black
                        )
                    }
                    when (ai) {
                        is AiResult.Ok, is AiResult.Streaming -> {
                            val text = when (ai) {
                                is AiResult.Ok -> ai.text
                                is AiResult.Streaming -> ai.partial
                                else -> ""
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                // Models emit markdown; strip bold + heading markers,
                                // pretty-print bullets.
                                Text(
                                    text
                                        .replace("**", "")
                                        .replace(Regex("(?m)^#{1,6}\\s*"), "")
                                        .replace(Regex("(?m)^\\*\\s*"), "•  "),
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = 17.sp,
                                        lineHeight = 24.sp
                                    ),
                                    color = Color(0xFF111111)
                                )
                                if (ai is AiResult.Streaming) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            strokeWidth = 2.dp,
                                            color = Color(0xFF111111)
                                        )
                                        Text(
                                            "typing…",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFF444444)
                                        )
                                    }
                                }
                            }
                        }
                        is AiResult.Pending -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp))
                            Text(
                                "AI is decoding the label…",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        is AiResult.Unavailable -> Text(
                            "AI explanation unavailable (${ai.reason}).\n" +
                                "Check Settings for the API key and relay configuration.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color(0xFF111111)
                        )
                    }
                }
            }

            // Nutrition pills — wrapped, everything visible without scrolling.
            // Per-serving values when the record has them (they match the package label).
            // Label scans have no structured nutrition, so pills are skipped there.
            if (!fromLabel) {
                Text(
                    if (hasServingData(product)) {
                        "Nutrition per serving — ${product.servingSize ?: "one serving"}"
                    } else {
                        "Nutrition per 100 g"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val pills = nutritionPills(product)
                if (pills.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pills.forEach { label ->
                            AssistChip(onClick = {}, label = { Text(label) })
                        }
                    }
                }
            }

            // Ingredients come from the database record; a label scan already showed its
            // OCR text above, so there is nothing extra to add here.
            if (!fromLabel) SectionCard(title = "Ingredients") {
                val ingredients = product.ingredientsText?.takeIf { it.isNotBlank() }
                if (ingredients != null) {
                    SelectionContainer {
                        Text(ingredients, style = MaterialTheme.typography.bodyMedium)
                    }
                } else {
                    val context = LocalContext.current
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "No ingredient list in the database yet for this product — " +
                                "that's also why details here are thinner than usual.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val editUrl = "https://world.openfoodfacts.org/cgi/product.pl" +
                            "?type=edit&code=$barcode"
                        val intent = remember(editUrl) {
                            Intent(Intent.ACTION_VIEW, android.net.Uri.parse(editUrl))
                        }
                        TextButton(onClick = { runCatching { context.startActivity(intent) } }) {
                            Text("Help complete it on Open Food Facts ↗")
                        }
                    }
                }
            }

            if (product.allergensTags.isNotEmpty()) {
                SectionCard(title = "Allergens") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        product.allergensTags.take(8).forEach { tag ->
                            AssistChip(onClick = {}, label = { Text(prettyTag(tag)) })
                        }
                    }
                }
            }

            if (product.additivesTags.isNotEmpty()) {
                SectionCard(title = "Additives") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        product.additivesTags.take(12).forEach { tag ->
                            AssistChip(onClick = {}, label = { Text(tag.substringAfter("en:").uppercase()) })
                        }
                    }
                }
            }

            Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
                Text(if (fromHistory) "Back to history" else "Scan again")
            }

            Text(
                "Barcode $barcode",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ZoomableProductImage(model: Any?) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(240.dp),
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = model,
            contentDescription = "Product image — pinch to zoom, double-tap to reset",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
                // Pinch: only multi-pointer events are consumed, so single-finger
                // drags still scroll the page normally.
                .pointerInput("pinch") {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            if (event.changes.size >= 2) {
                                val zoom = event.calculateZoom()
                                val pan = event.calculatePan()
                                scale = (scale * zoom).coerceIn(1f, 6f)
                                if (scale > 1f) {
                                    val maxX = (scale - 1f) * size.width / 2
                                    val maxY = (scale - 1f) * size.height / 2
                                    offset = Offset(
                                        (offset.x + pan.x).coerceIn(-maxX, maxX),
                                        (offset.y + pan.y).coerceIn(-maxY, maxY)
                                    )
                                } else {
                                    offset = Offset.Zero
                                }
                                event.changes.forEach { it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                        if (scale <= 1.01f) {
                            scale = 1f
                            offset = Offset.Zero
                        }
                    }
                }
                .pointerInput("double-tap") {
                    detectTapGestures(onDoubleTap = {
                        if (scale > 1f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                            offset = Offset.Zero
                        }
                    })
                }
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                }
        )
        if (scale > 1.01f) {
            Text(
                "double-tap to reset",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
            )
        }
    }
}

@Composable
internal fun SectionCard(title: String, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            content()
        }
    }
}

@Composable
private fun ScoreRing(score: Int, color: Color) {
    Box(contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = { score / 100f },
            modifier = Modifier.size(36.dp),
            strokeWidth = 4.dp,
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
        )
        Text(
            score.toString(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun NutriScoreBadge(grade: String?) {
    val letter = grade?.lowercase()?.take(1) ?: return
    val color = when (letter) {
        "a" -> Color(0xFF038141)
        "b" -> Color(0xFF85BB2F)
        "c" -> Color(0xFFFECB02)
        "d" -> Color(0xFFEE8100)
        "e" -> Color(0xFFE63E11)
        else -> return
    }
    Box(
        modifier = Modifier
            .size(36.dp)
            .background(color, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            letter.uppercase(),
            color = Color.White,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium
        )
    }
}

