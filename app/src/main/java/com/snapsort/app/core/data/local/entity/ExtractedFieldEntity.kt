package com.snapsort.app.core.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.snapsort.app.domain.model.ExtractedField
import com.snapsort.app.domain.model.ExtractedFieldType

/**
 * Room entity for one structured value extracted from a
 * screenshot's OCR text. [type] persists the
 * [ExtractedFieldType] name.
 */
@Entity(
    tableName = "extracted_fields",
    indices = [Index(value = ["screenshotId"])]
)
data class ExtractedFieldEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val screenshotId: Long,
    val type: String,
    val value: String
)

fun ExtractedFieldEntity.toDomain(): ExtractedField = ExtractedField(
    id = id,
    screenshotId = screenshotId,
    type = ExtractedFieldType.fromStored(type),
    value = value
)

fun ExtractedField.toEntity(): ExtractedFieldEntity = ExtractedFieldEntity(
    id = id,
    screenshotId = screenshotId,
    type = type.name,
    value = value
)
