package com.snapsort.app.domain.repository

import com.snapsort.app.domain.model.OcrStatus
import com.snapsort.app.domain.model.OcrLine
import com.snapsort.app.domain.model.OcrResult
import com.snapsort.app.domain.model.Screenshot
import kotlinx.coroutines.flow.Flow

/**
 * Screenshot data access.
 *
 * Writes keep the FTS4 index in sync with the screenshot row in the
 * same transaction ([upsert], [update], [delete], [updateOcrResult]),
 * so full-text search never observes a row without its index entry
 * (or vice versa). Implementations run all disk work on background
 * dispatchers.
 */
interface ScreenshotRepository {

    fun observeAll(): Flow<List<Screenshot>>

    fun observeByFolder(folderId: Long): Flow<List<Screenshot>>

    fun search(query: String): Flow<List<Screenshot>>

    suspend fun getById(id: Long): Screenshot?

    suspend fun count(): Int

    /** Insert or replace; returns the row id. Syncs the FTS row. */
    suspend fun upsert(screenshot: Screenshot): Long

    /** Update an existing row; syncs the FTS row. */
    suspend fun update(screenshot: Screenshot)

    /** Delete the row, its FTS entry, and its tag links. */
    suspend fun delete(id: Long)

    suspend fun setFavorite(id: Long, isFavorite: Boolean)

    /**
     * Persist an OCR outcome for [id] and re-index its text in the
     * same transaction. [status] is typically [OcrStatus.DONE].
     */
    suspend fun updateOcrResult(
        id: Long,
        ocrText: String,
        ocrLanguage: String?,
        status: OcrStatus,
        scannedAtMillis: Long?
    )

    /** Persist status + attempt counter (queue bookkeeping). */
    suspend fun setOcrStatus(id: Long, status: OcrStatus, attempts: Int)

    /**
     * Persist a finished OCR [result] (text + line boxes) atomically:
     * screenshot row, its FTS entry, and its `ocr_lines` rows are
     * replaced in one transaction. Status becomes [OcrStatus.DONE].
     */
    suspend fun saveOcrResult(
        id: Long,
        result: OcrResult,
        attempts: Int,
        scannedAtMillis: Long?
    )

    fun observeOcrLines(screenshotId: Long): Flow<List<OcrLine>>

    suspend fun ocrLinesFor(screenshotId: Long): List<OcrLine>
}
