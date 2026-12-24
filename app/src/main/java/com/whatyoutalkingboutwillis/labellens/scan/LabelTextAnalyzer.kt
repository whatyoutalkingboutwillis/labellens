package com.whatyoutalkingboutwillis.labellens.scan

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Reads printed text from camera frames on-device via ML Kit Text Recognition (bundled
 * Latin model — no network, no keys). This is the fallback for products whose database
 * record is missing or skeletal: the user is holding the box, so read the box.
 *
 * One recognition in flight at a time; every frame is closed exactly once. Results are
 * delivered through [onText] on the main thread (ML Kit's default task executor).
 */
class LabelTextAnalyzer(
    private val onText: (String) -> Unit,
) : ImageAnalysis.Analyzer {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val busy = AtomicBoolean(false)

    override fun analyze(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image
        if (mediaImage == null || !busy.compareAndSet(false, true)) {
            imageProxy.close()
            return
        }
        val input = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        recognizer.process(input)
            .addOnSuccessListener { text ->
                val joined = text.textBlocks.joinToString("\n") { it.text }.trim()
                if (joined.length >= 12) onText(joined)
            }
            .addOnCompleteListener {
                busy.set(false)
                imageProxy.close()
            }
    }

    fun close() {
        runCatching { recognizer.close() }
    }
}
