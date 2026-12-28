package com.snapsort.app.domain.repository

import com.snapsort.app.domain.model.ExtractedField
import kotlinx.coroutines.flow.Flow

/** Extracted-field data access (structured values from OCR text). */
interface ExtractedFieldRepository {

    fun observeForScreenshot(screenshotId: Long): Flow<List<ExtractedField>>

    suspend fun fieldsForScreenshot(screenshotId: Long): List<ExtractedField>

    /** Insert or replace; returns the row id. */
    suspend fun upsert(field: ExtractedField): Long

    suspend fun deleteForScreenshot(screenshotId: Long)
}
