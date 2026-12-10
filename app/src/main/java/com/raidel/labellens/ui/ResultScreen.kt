@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)

package com.raidel.labellens.ui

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.raidel.labellens.data.AiResult
import com.raidel.labellens.data.OffProduct
import com.raidel.labellens.data.nutritionPills

@Composable
fun ResultScreen(
    barcode: String,
    product: OffProduct,
    ai: AiResult,
    source: String,
    fromHistory: Boolean,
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
            // Hero image — full width, big enough to read the label; pinch to zoom
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                ZoomableProductImage(
                    model = product.imageFrontUrl ?: product.imageFrontSmallUrl
                )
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

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val verdict = verdictFor(product.nutriscoreGrade)
                if (verdict != null) {
                    NutriScoreBadge(product.nutriscoreGrade)
                    Text("Nutri-Score", style = MaterialTheme.typography.labelLarge)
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

            // Quick take — the Yuka pattern: reassure first, warn second, instantly scannable
            val flags = nutritionFlags(product)
            if (flags.isNotEmpty()) {
                SectionCard(title = "Quick take") {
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
                                // Models emit markdown; strip bold markers, pretty-print bullets.
                                Text(
                                    text
                                        .replace("**", "")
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

            // Nutrition pills — wrapped, everything visible without scrolling
            val pills = nutritionPills(product.nutriments)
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

            product.ingredientsText?.takeIf { it.isNotBlank() }?.let { ingredients ->
                SectionCard(title = "Ingredients") {
                    SelectionContainer {
                        Text(ingredients, style = MaterialTheme.typography.bodyMedium)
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

internal data class Verdict(val word: String, val color: Color)

internal fun verdictFor(grade: String?): Verdict? = when (grade?.lowercase()?.take(1)) {
    "a" -> Verdict("Excellent", Color(0xFF038141))
    "b" -> Verdict("Good", Color(0xFF85BB2F))
    "c" -> Verdict("Decent", Color(0xFFFECB02))
    "d" -> Verdict("Mediocre", Color(0xFFEE8100))
    "e" -> Verdict("Bad", Color(0xFFE63E11))
    else -> null
}

internal fun nutritionFlags(p: OffProduct): List<Pair<Boolean, String>> {
    // (isPositive, text) rows for the Quick take card; UK FSA per-100g thresholds.
    val rows = mutableListOf<Pair<Boolean, String>>()
    val n = p.nutriments
    if (p.additivesTags.isEmpty()) rows.add(true to "No additives declared")
    n?.sugars100g?.let {
        when {
            it < 5f -> rows.add(true to "Low sugar (${fmt(it)} g / 100 g)")
            it > 22.5f -> rows.add(false to "High sugar (${fmt(it)} g / 100 g)")
        }
    }
    n?.salt100g?.let {
        when {
            it < 0.3f -> rows.add(true to "Low salt (${fmt(it)} g / 100 g)")
            it > 1.5f -> rows.add(false to "High salt (${fmt(it)} g / 100 g)")
        }
    }
    n?.saturatedFat100g?.let {
        when {
            it < 1.5f -> rows.add(true to "Low saturated fat (${fmt(it)} g / 100 g)")
            it > 5f -> rows.add(false to "High saturated fat (${fmt(it)} g / 100 g)")
        }
    }
    n?.fiber100g?.takeIf { it > 3f }?.let { rows.add(true to "Good fibre (${fmt(it)} g / 100 g)") }
    n?.proteins100g?.takeIf { it > 10f }?.let { rows.add(true to "High protein (${fmt(it)} g / 100 g)") }
    if (p.allergensTags.isNotEmpty()) {
        rows.add(false to "Contains: " + p.allergensTags.joinToString(", ") { prettyTag(it) })
    }
    return rows
}

private fun fmt(d: Double): String =
    if (d == d.toLong().toDouble()) d.toLong().toString() else String.format("%.1f", d)

private fun prettyTag(tag: String): String =
    tag.substringAfter("en:").replace('_', ' ').replaceFirstChar { it.uppercase() }

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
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
internal fun NutriScoreBadge(grade: String?) {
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

