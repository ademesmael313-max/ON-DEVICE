package com.snapsort.app.domain.ocr

import android.graphics.Bitmap
import com.snapsort.app.domain.model.OcrResult

/**
 * Text-recognition engine contract. The pipeline depends only on
 * this interface, so engines can be swapped (ML Kit today, another
 * on-device engine later) without touching queue/tiling/storage.
 *
 * Implementations must be safe to call from background threads and
 * must never use the network: recognition is fully on-device, so
 * airplane mode is a non-event.
 */
interface OcrEngine {

    /**
     * Recognizes text in [bitmap]. Returned line boxes are in the
     * bitmap's own pixel coordinates (pre-scale); callers that
     * downsampled/tiled remap them to original-image coordinates.
     *
     * @param rotationDegrees clockwise rotation to apply before
     * recognition (from EXIF orientation; 0 for most screenshots).
     */
    suspend fun recognize(bitmap: Bitmap, rotationDegrees: Int = 0): OcrResult

    /** Releases native resources. Safe to call multiple times. */
    fun close()
}
