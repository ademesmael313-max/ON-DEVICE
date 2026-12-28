package com.snapsort.app.core.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.snapsort.app.domain.model.Screenshot

/**
 * Room entity for a screenshot row. Timestamps are epoch millis.
 * [ocrText] holds on-device recognized text; it is never logged
 * or uploaded. [contentUri] is the MediaStore URI string.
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
    val ocrText: String = "",
    val ocrLanguage: String? = null,
    val classification: String? = null,
    val folderId: Long? = null,
    val isFavorite: Boolean = false,
    val isArchived: Boolean = false,
    val scannedAtMillis: Long? = null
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
    ocrText = ocrText,
    ocrLanguage = ocrLanguage,
    classification = classification,
    folderId = folderId,
    isFavorite = isFavorite,
    isArchived = isArchived,
    scannedAtMillis = scannedAtMillis
)
