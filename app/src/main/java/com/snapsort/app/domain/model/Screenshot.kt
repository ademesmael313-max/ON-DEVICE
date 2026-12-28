package com.snapsort.app.domain.model

/**
 * Domain model for a screenshot. [contentUri] is a MediaStore URI
 * string used by Coil; the original file is never moved or deleted
 * by the app without explicit user confirmation.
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
    val ocrText: String,
    val ocrLanguage: String?,
    val classification: String?,
    val folderId: Long?,
    val isFavorite: Boolean,
    val isArchived: Boolean,
    val scannedAtMillis: Long?
)
