package com.snapsort.app.core.data.ocr

import android.graphics.Bitmap
import android.net.Uri
import com.snapsort.app.core.common.IoDispatcher
import com.snapsort.app.domain.model.BoundingBox
import com.snapsort.app.domain.model.OcrLine
import com.snapsort.app.domain.model.OcrResult
import com.snapsort.app.domain.model.Screenshot
import com.snapsort.app.domain.ocr.OcrEngine
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Runs one screenshot through the engine: safe downsampling,
 * vertical tiling for very tall images, and merging of tile
 * results back into original-image coordinates with overlap
 * de-duplication. Text/line merge is pure and testable.
 *
 * All bitmaps (loaded image and every tile) are recycled in
 * `finally`, keeping per-item peak memory at one downsampled
 * image plus one tile — the heart of the 500-image no-OOM goal.
 */
class OcrProcessor @Inject constructor(
    private val engine: OcrEngine,
    private val bitmapLoader: BitmapLoader,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {

    suspend fun process(screenshot: Screenshot): OcrResult =
        withContext(ioDispatcher) {
            val loaded = bitmapLoader.loadDownsampled(Uri.parse(screenshot.contentUri))
            try {
                val bitmap = loaded.bitmap
                if (!ImageTiling.shouldTile(bitmap.width, bitmap.height)) {
                    val result = engine.recognize(bitmap, loaded.rotationDegrees)
                    return@withContext remap(result, scale = loaded.scaleToOriginal)
                }

                val mergedLines = mutableListOf<OcrLine>()
                var language: String? = null
                for (region in ImageTiling.tileRegions(bitmap.width, bitmap.height)) {
                    val tile = Bitmap.createBitmap(
                        bitmap,
                        region.x,
                        region.y,
                        region.width,
                        region.height
                    )
                    try {
                        val tileResult = engine.recognize(tile, loaded.rotationDegrees)
                        if (language == null) language = tileResult.language
                        val remapped = remap(
                            tileResult,
                            scale = loaded.scaleToOriginal,
                            offsetX = (region.x * loaded.scaleToOriginal).toInt(),
                            offsetY = (region.y * loaded.scaleToOriginal).toInt()
                        )
                        mergedLines += remapped.lines
                    } finally {
                        if (!tile.isRecycled) tile.recycle()
                    }
                }

                val deduped = dedupeLines(mergedLines)
                OcrResult(
                    text = deduped.joinToString(separator = "\n") { it.text },
                    language = language,
                    lines = deduped
                )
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
