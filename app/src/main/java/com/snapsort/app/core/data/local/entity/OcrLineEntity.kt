package com.snapsort.app.core.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.snapsort.app.domain.model.BoundingBox
import com.snapsort.app.domain.model.OcrLine

/**
 * One recognized OCR line with its bounding box, in
 * original-image pixel coordinates. Persisted so search matches
 * can be highlighted on the screenshot later.
 */
@Entity(
    tableName = "ocr_lines",
    indices = [Index(value = ["screenshotId"])]
)
data class OcrLineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val screenshotId: Long,
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val blockIndex: Int = 0,
    val lineIndex: Int = 0
)

fun OcrLineEntity.toDomain(): OcrLine = OcrLine(
    id = id,
    screenshotId = screenshotId,
    text = text,
    boundingBox = BoundingBox(left = left, top = top, right = right, bottom = bottom),
    blockIndex = blockIndex,
    lineIndex = lineIndex
)

fun OcrLine.toEntity(): OcrLineEntity = OcrLineEntity(
    id = id,
    screenshotId = screenshotId,
    text = text,
    left = boundingBox.left,
    top = boundingBox.top,
    right = boundingBox.right,
    bottom = boundingBox.bottom,
    blockIndex = blockIndex,
    lineIndex = lineIndex
)
