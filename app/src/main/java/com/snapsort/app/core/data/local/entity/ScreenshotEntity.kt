package com.snapsort.app.core.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.snapsort.app.domain.model.OcrStatus
import com.snapsort.app.domain.model.Screenshot

/**
 * Room entity for a screenshot row. Timestamps are epoch millis.
 * [ocrText] holds on-device recognized text; it is never logged
 * or uploaded. [contentUri] is the MediaStore URI string.
 * [ocrStatus] persists the [OcrStatus] name (column added in v2).
 */
@Entity(
    tableName = "screenshots",
    indices = [
        Index(value = ["mediaStoreId"], unique = true),
        Index(value = ["folderId"]),
        Index(value = ["dateTakenMillis"])
    ]
)
data class ScreenshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mediaStoreId: Long,
    val contentUri: String,
    val displayName: String,
    val dateTakenMillis: Long,
    val dateAddedMillis: Long,
    val width: Int,
    val height: Int,
    val fileSizeBytes: Long,
    val ocrStatus: String = OcrStatus.PENDING.name,
    val ocrText: String = "",
    val ocrLanguage: String? = null,
    val category: String? = null,
    val folderId: Long? = null,
    val isFavorite: Boolean = false,
    val isArchived: Boolean = false,
    val scannedAtMillis: Long? = null,
    val ocrAttempts: Int = 0,
    val categoryConfidence: Float = 0f,
    val isNeedsReview: Boolean = false,
    val isUserCorrected: Boolean = false
)

fun ScreenshotEntity.toDomain(): Screenshot = Screenshot(
    id = id,
    mediaStoreId = mediaStoreId,
    contentUri = contentUri,
    displayName = displayName,
    dateTakenMillis = dateTakenMillis,
    dateAddedMillis = dateAddedMillis,
    width = width,
    height = height,
    fileSizeBytes = fileSizeBytes,
    ocrStatus = OcrStatus.fromStored(ocrStatus),
    ocrText = ocrText,
    ocrLanguage = ocrLanguage,
    category = category,
    folderId = folderId,
    isFavorite = isFavorite,
    isArchived = isArchived,
    scannedAtMillis = scannedAtMillis,
    ocrAttempts = ocrAttempts,
    categoryConfidence = categoryConfidence,
    isNeedsReview = isNeedsReview,
    isUserCorrected = isUserCorrected
)

fun Screenshot.toEntity(): ScreenshotEntity = ScreenshotEntity(
    id = id,
    mediaStoreId = mediaStoreId,
    contentUri = contentUri,
    displayName = displayName,
    dateTakenMillis = dateTakenMillis,
    dateAddedMillis = dateAddedMillis,
    width = width,
    height = height,
    fileSizeBytes = fileSizeBytes,
    ocrStatus = ocrStatus.name,
    ocrText = ocrText,
    ocrLanguage = ocrLanguage,
    category = category,
    folderId = folderId,
    isFavorite = isFavorite,
    isArchived = isArchived,
    scannedAtMillis = scannedAtMillis,
    ocrAttempts = ocrAttempts,
    categoryConfidence = categoryConfidence,
    isNeedsReview = isNeedsReview,
    isUserCorrected = isUserCorrected
)
