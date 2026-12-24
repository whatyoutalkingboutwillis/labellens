@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)

package com.whatyoutalkingboutwillis.labellens.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.whatyoutalkingboutwillis.labellens.data.DIET_OPTIONS

private val BRAND_GREEN = Color(0xFF34D399)
private val BRAND_DARK = Color(0xFF0B1220)

@Composable
fun OnboardingScreen(onFinished: (name: String, diets: Set<String>) -> Unit) {
    val pagerState = rememberPagerState(pageCount = { 4 })

    Scaffold { inner ->
        Column(
            modifier = Modifier
                .padding(inner)
                .fillMaxSize()
                .background(BRAND_GREEN)
                .systemBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { onFinished("", emptySet()) }) {
                    Text("Skip", color = Color.White)
                }
            }

            HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { page ->
                when (page) {
                    0 -> WelcomePage()
                    1 -> ScorePage()
                    2 -> AiPage()
                    3 -> ProfilePage(onFinished)
                }
            }

            // Dots
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 28.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(4) { i ->
                    val active = pagerState.currentPage == i
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 5.dp)
                            .size(if (active) 12.dp else 9.dp)
                            .background(
                                if (active) Color.White else Color.White.copy(alpha = 0.45f),
                                CircleShape
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun WelcomePage() {
    OnboardingPage(
        title = "Welcome!",
        body = "LabelLens scans any barcode and tells you what's really inside — " +
            "ingredients decoded, nutrition explained, no guessing."
    ) {
        LensArt()
    }
}

@Composable
private fun ScorePage() {
    OnboardingPage(
        title = "Honest scores",
        body = "Official Nutri-Score when it exists — and our own computed score when it " +
            "doesn't, so every product gets a verdict."
    ) {
        LensArt()
    }
}

@Composable
private fun AiPage() {
    OnboardingPage(
        title = "AI that decodes labels",
        body = "Every ingredient explained in plain English — what it does, what to watch " +
            "for, and an honest bottom line."
    ) {
        LensArt(showScanLine = true)
    }
}

@Composable
private fun ProfilePage(onFinished: (name: String, diets: Set<String>) -> Unit) {
    var name by remember { mutableStateOf("") }
    var diets by remember { mutableStateOf(emptySet<String>()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(
            "Make it yours",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            textAlign = TextAlign.Center
        )
        Text(
            "Tell LabelLens what you avoid — every scan gets a personal flag. " +
                "Stored on this device; no account needed.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.92f),
            textAlign = TextAlign.Center
        )
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(30) },
            label = { Text("Your name (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            "What should LabelLens watch for?",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White,
            modifier = Modifier.fillMaxWidth()
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DIET_OPTIONS.forEach { opt ->
                FilterChip(
                    selected = opt.id in diets,
                    onClick = {
                        diets = if (opt.id in diets) diets - opt.id else diets + opt.id
                    },
                    label = { Text(opt.label) }
                )
            }
        }
        Button(
            onClick = { onFinished(name, diets) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Start scanning")
        }
    }
}

@Composable
private fun OnboardingPage(
    title: String,
    body: String,
    art: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(220.dp)
                .background(Color.White, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            art()
        }
        Text(
            title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 28.dp)
        )
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.92f),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 10.dp)
        )
    }
}

/** The launcher motif, drawn live: lens ring over barcode bars with the scan line. */
@Composable
private fun LensArt(showScanLine: Boolean = false) {
    Canvas(modifier = Modifier.size(150.dp)) {
        val c = size.center
        val r = size.minDimension * 0.30f

        // bars
        val barH = r * 0.95f
        val bars = listOf(
            -0.52f * r to 0.10f * r,
            -0.24f * r to 0.06f * r,
            -0.06f * r to 0.16f * r,
            0.24f * r to 0.06f * r,
            0.42f * r to 0.10f * r
        )
        bars.forEachIndexed { i, (dx, w) ->
            drawRect(
                color = if (i == 2) BRAND_GREEN else BRAND_DARK,
                topLeft = Offset(c.x + dx, c.y - barH / 2),
                size = androidx.compose.ui.geometry.Size(w, barH)
            )
        }
        if (showScanLine) {
            drawLine(
                color = BRAND_GREEN,
                start = Offset(c.x - r * 1.15f, c.y),
                end = Offset(c.x + r * 1.15f, c.y),
                strokeWidth = size.minDimension * 0.03f,
                cap = androidx.compose.ui.graphics.StrokeCap.Round
            )
        }
        // ring
        drawCircle(
            color = BRAND_DARK,
            radius = r,
            center = c,
            style = Stroke(width = size.minDimension * 0.045f)
        )
    }
}
