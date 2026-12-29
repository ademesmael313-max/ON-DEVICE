package com.snapsort.app.core.data.ocr

import android.graphics.Bitmap
import android.graphics.Rect
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.snapsort.app.domain.model.BoundingBox
import com.snapsort.app.domain.model.OcrLine
import com.snapsort.app.domain.model.OcrResult
import com.snapsort.app.domain.ocr.OcrEngine
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * ML Kit Text Recognition v2 engine (Latin script, bundled model).
 *
 * `TextRecognizerOptions.DEFAULT_OPTIONS` uses the model bundled
 * in the APK — recognition is fully on-device and works in
 * airplane mode; nothing is downloaded or uploaded. The Task API
 * is bridged to coroutines with success/failure listeners (no
 * extra play-services coroutines artifact needed).
 *
 * The client is process-wide and thread-safe; [close] releases it.
 * Line boxes are returned in the input bitmap's pixel coordinates.
 */
class MlKitOcrEngine @Inject constructor() : OcrEngine {

    private val recognizer: TextRecognizer =
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    override suspend fun recognize(bitmap: Bitmap, rotationDegrees: Int): OcrResult {
        val inputImage = InputImage.fromBitmap(bitmap, rotationDegrees)
        val visionText = suspendCancellableCoroutine { continuation ->
            recognizer.process(inputImage)
                .addOnSuccessListener { result ->
                    if (continuation.isActive) continuation.resume(result)
                }
                .addOnFailureListener { error ->
                    if (continuation.isActive) continuation.resumeWithException(error)
                }
        }

        val lines = mutableListOf<OcrLine>()
        visionText.textBlocks.forEachIndexed { blockIndex, block ->
            block.lines.forEachIndexed { lineIndex, line ->
                val box = line.boundingBox?.toBoundingBox()
                    ?: block.boundingBox?.toBoundingBox()
                if (box != null && line.text.isNotBlank()) {
                    lines += OcrLine(
                        text = line.text,
                        boundingBox = box,
                        blockIndex = blockIndex,
                        lineIndex = lineIndex
                    )
                }
            }
        }

        // Fallback: engine returned text without usable line boxes.
        if (lines.isEmpty() && visionText.text.isNotBlank()) {
            lines += OcrLine(
                text = visionText.text,
                boundingBox = BoundingBox(0, 0, bitmap.width, bitmap.height)
            )
        }

        return OcrResult(
            text = visionText.text,
            language = null,
            lines = lines
        )
    }

    override fun close() {
        recognizer.close()
    }

    private fun Rect.toBoundingBox(): BoundingBox =
        BoundingBox(left = left, top = top, right = right, bottom = bottom)
}
