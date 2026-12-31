package com.snapsort.app.core.data.ocr

import android.net.Uri
import com.snapsort.app.core.common.IoDispatcher
import com.snapsort.app.domain.model.BoundingBox
import com.snapsort.app.domain.model.OcrLine
import com.snapsort.app.domain.model.OcrResult
import com.snapsort.app.domain.model.Screenshot
import com.snapsort.app.domain.ocr.OcrEngine
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject

/**
 * Runs one screenshot through the engine.
 *
 * Flow: probe bounds/EXIF (decoding nothing), plan strips from
 * the **display** dimensions with a width-only sample size, then
 * decode and recognize one overlapping strip at a time via
 * `BitmapRegionDecoder`. Peak memory is a single strip no matter
 * how tall the screenshot is (1080×9000 included) — the heart of
 * the 500-image no-OOM goal. Strips arrive display-oriented
 * (loader rotates them), so the engine runs at rotation 0 and
 * boxes need only scale + strip offset to land in original
 * display coordinates. Overlap duplicates are merged away.
 *
 * All strip bitmaps are recycled as soon as their strip is done.
 * Recognized text is never logged.
 */
class OcrProcessor @Inject constructor(
    private val engine: OcrEngine,
    private val bitmapLoader: BitmapLoader,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {

    suspend fun process(screenshot: Screenshot): OcrResult =
        withContext(ioDispatcher) {
            val uri = Uri.parse(screenshot.contentUri)
            val info = bitmapLoader.probe(uri)
                ?: throw IOException("Not a decodable image: ${screenshot.contentUri}")
            val plan = bitmapLoader.planStrips(info)

            val stripped = bitmapLoader.withRegionDecoder(uri) { decoder ->
                val mergedLines = mutableListOf<OcrLine>()
                var language: String? = null
                for ((index, storedRect) in plan.storedRects.withIndex()) {
                    currentCoroutineContext().ensureActive()
                    val strip = bitmapLoader.decodeRegion(decoder, storedRect, plan)
                    try {
                        val result = engine.recognize(strip, rotationDegrees = 0)
                        if (language == null) language = result.language
                        // Scale from the actual decoded strip size
                        // (region decoding may round a few pixels);
                        // added back, the strip's display-space top
                        // puts the box in original-image coordinates.
                        val scale = plan.displayWidth.toFloat() / strip.width
                        mergedLines += remap(
                            result,
                            scale = scale,
                            offsetY = plan.displayRects[index].y
                        ).lines
                    } finally {
                        if (!strip.isRecycled) strip.recycle()
                    }
                }
                val deduped = dedupeLines(mergedLines)
                OcrResult(
                    text = deduped.joinToString(separator = "\n") { it.text },
                    language = language,
                    lines = deduped
                )
            }
            if (stripped != null) return@withContext stripped

            // Region decoding unsupported for this format (rare).
            // Whole-image decode is only memory-safe for modest
            // heights; taller images fail so the queue retries them
            // rather than risking an OOM that kills the process.
            if (plan.displayHeight > FALLBACK_MAX_HEIGHT) {
                throw IOException(
                    "Region decoding unsupported for very tall image: ${screenshot.contentUri}"
                )
            }
            processWholeImage(uri, info)
        }

    /** Fallback: one whole-image decode, engine rotates via EXIF degrees. */
    private suspend fun processWholeImage(
        uri: Uri,
        info: BitmapLoader.ImageInfo
    ): OcrResult {
        val loaded = bitmapLoader.loadDownsampled(uri, info)
        try {
            val result = engine.recognize(loaded.bitmap, loaded.rotationDegrees)
            return remap(result, scale = loaded.scaleToOriginal)
        } finally {
            if (!loaded.bitmap.isRecycled) loaded.bitmap.recycle()
        }
    }

    /** Scales/offsets line boxes into original-image coordinates. */
    private fun remap(
        result: OcrResult,
        scale: Float,
        offsetX: Int = 0,
        offsetY: Int = 0
    ): OcrResult = result.copy(
        lines = result.lines.map { line ->
            val box = line.boundingBox
            line.copy(
                boundingBox = BoundingBox(
                    left = (box.left * scale).toInt() + offsetX,
                    top = (box.top * scale).toInt() + offsetY,
                    right = (box.right * scale).toInt() + offsetX,
                    bottom = (box.bottom * scale).toInt() + offsetY
                )
            )
        }
    )

    companion object {
        /** Max original display height for the whole-image fallback, px. */
        const val FALLBACK_MAX_HEIGHT = 6_000

        /**
         * Removes lines duplicated by tile overlap: same normalized
         * text whose boxes overlap substantially. First occurrence
         * (earlier tile) wins; result is reading-order sorted.
         */
        fun dedupeLines(lines: List<OcrLine>): List<OcrLine> {
            val kept = mutableListOf<OcrLine>()
            for (line in lines) {
                val normalized = line.text.trim().lowercase()
                val duplicate = kept.any { other ->
                    other.text.trim().lowercase() == normalized &&
                        boxesOverlap(other.boundingBox, line.boundingBox)
                }
                if (!duplicate) kept += line
            }
            return kept.sortedWith(
                compareBy<OcrLine> { it.boundingBox.top }
                    .thenBy { it.boundingBox.left }
            )
        }

        private fun boxesOverlap(a: BoundingBox, b: BoundingBox): Boolean {
            val overlapWidth = minOf(a.right, b.right) - maxOf(a.left, b.left)
            val overlapHeight = minOf(a.bottom, b.bottom) - maxOf(a.top, b.top)
            if (overlapWidth <= 0 || overlapHeight <= 0) return false
            val minArea = minOf(
                (a.right - a.left).coerceAtLeast(1) * (a.bottom - a.top).coerceAtLeast(1),
                (b.right - b.left).coerceAtLeast(1) * (b.bottom - b.top).coerceAtLeast(1)
            )
            return overlapWidth * overlapHeight > minArea / 2
        }
    }
}
