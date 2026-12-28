package com.snapsort.app.domain.model

/**
 * Domain model for a screenshot.
 *
 * Field mapping to the storage spec: [mediaStoreId] is the MediaStore
 * id, [contentUri] the item URI, [fileSizeBytes] the size, and
 * [category] the classifier-assigned category key (e.g. a built-in
 * folder's icon name such as `"receipt"`), with [folderId] the
 * resolved folder row when one applies. [contentUri] is a MediaStore
 * URI string used by Coil; the original file is never moved or
 * deleted by the app without explicit user confirmation.
 */
data class Screenshot(
    val id: Long,
    val mediaStoreId: Long,
    val contentUri: String,
    val displayName: String,
    val dateTakenMillis: Long,
    val dateAddedMillis: Long,
    val width: Int,
    val height: Int,
    val fileSizeBytes: Long,
    val ocrStatus: OcrStatus,
    val ocrText: String,
    val ocrLanguage: String?,
    val category: String?,
    val folderId: Long?,
    val isFavorite: Boolean,
    val isArchived: Boolean,
    val scannedAtMillis: Long?,
    val ocrAttempts: Int = 0,
    val categoryConfidence: Float = 0f,
    val isNeedsReview: Boolean = false,
    val isUserCorrected: Boolean = false
)
