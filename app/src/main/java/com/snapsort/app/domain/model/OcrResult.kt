package com.snapsort.app.domain.model

/** Axis-aligned bounding box in original-image pixel coordinates. */
data class BoundingBox(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
)

/**
 * One recognized line with its bounding box (original-image
 * coordinates). Persisted per line so search matches can be
 * highlighted later. [blockIndex]/[lineIndex] preserve reading
 * order within the source image.
 */
data class OcrLine(
    val id: Long = 0L,
    val screenshotId: Long = 0L,
    val text: String,
    val boundingBox: BoundingBox,
    val blockIndex: Int = 0,
    val lineIndex: Int = 0
)

/**
 * OCR outcome for one image (or one merged set of tiles).
 * [text] is the full recognized text; [lines] carry boxes for
 * highlighting. [language] is a BCP-47-ish tag when the engine
 * reports one (ML Kit Latin returns "und" usually; we keep null
 * rather than guessing).
 */
data class OcrResult(
    val text: String,
    val language: String?,
    val lines: List<OcrLine>
)
