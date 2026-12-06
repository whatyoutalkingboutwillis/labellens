package com.raidel.labellens.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.raidel.labellens.data.AiResult
import com.raidel.labellens.data.OffProduct

@Composable
fun ResultScreen(
    barcode: String,
    product: OffProduct,
    ai: AiResult,
    onScanAgain: () -> Unit
) {
    Scaffold { inner ->
        Column(
            modifier = Modifier
                .padding(inner)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AsyncImage(
                    model = product.imageFrontSmallUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(72.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = product.productName?.takeIf { it.isNotBlank() } ?: "Unknown product",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = product.brands.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NutriScoreBadge(product.nutriscoreGrade)
                product.quantity?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium)
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "AI breakdown",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    when (ai) {
                        is AiResult.Ok -> Text(
                            ai.text,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        is AiResult.Pending -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp))
                            Text(
                                "AI is decoding the label\u2026",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        is AiResult.Unavailable -> Text(
                            "AI explanation unavailable (${ai.reason}).\n" +
                                "Add a Gemini API key in app/res/values/keys.xml to enable it.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            product.ingredientsText?.takeIf { it.isNotBlank() }?.let { ingredients ->
                Section(title = "Ingredients") {
                    Text(ingredients, style = MaterialTheme.typography.bodyMedium)
                }
            }

            if (product.allergensTags.isNotEmpty()) {
                Section(title = "Allergens") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        product.allergensTags.take(6).forEach { tag ->
                            AssistChip(onClick = {}, label = { Text(prettyTag(tag)) })
                        }
                    }
                }
            }

            Button(
                onClick = onScanAgain,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Scan again")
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
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        content()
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
            .background(color, CircleShape),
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

private fun prettyTag(tag: String): String =
    tag.substringAfter("en:").replace('_', ' ').replaceFirstChar { it.uppercase() }
