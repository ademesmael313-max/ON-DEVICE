package com.snapsort.app.domain.repository

import com.snapsort.app.domain.model.OcrStatus
import com.snapsort.app.domain.model.OcrLine
import com.snapsort.app.domain.model.OcrResult
import com.snapsort.app.domain.model.Screenshot
import androidx.paging.PagingData
import com.snapsort.app.domain.model.ScreenshotCategory
import com.snapsort.app.domain.model.SearchHit
import com.snapsort.app.domain.model.ScreenshotSort
import kotlinx.coroutines.flow.Flow

/**
 * Screenshot data access.
 *
 * Writes keep the FTS5 index in sync with the screenshot row in the
 * same transaction ([upsert], [update], [delete], [updateOcrResult]),
 * so full-text search never observes a row without its index entry
 * (or vice versa). Implementations run all disk work on background
 * dispatchers.
 */
interface ScreenshotRepository {

    fun observeAll(): Flow<List<Screenshot>>

    fun observeByFolder(folderId: Long): Flow<List<Screenshot>>

    /** Latest non-archived screenshots (Home "Recent"), bounded. */
    fun observeRecent(limit: Int): Flow<List<Screenshot>>

    /** Non-archived screenshot count (Home header). */
    fun observeCount(): Flow<Int>

    fun observeById(id: Long): Flow<Screenshot?>

    /** Paged non-archived screenshots, newest first (Home grid). */
    fun pagingAll(): Flow<PagingData<Screenshot>>

    /** Paged folder grid with sort + favorites/text filters. */
    fun pagingByFolder(
        folderId: Long,
        sort: ScreenshotSort,
        favoritesOnly: Boolean,
        hasTextOnly: Boolean
    ): Flow<PagingData<Screenshot>>

    fun search(query: String): Flow<List<Screenshot>>

    /**
     * Paged full-text search (safe prefix MATCH via FTS5/unicode61) with
     * filters. A blank/symbol-only [query] falls back to filtered
     * browsing without MATCH. Results are newest-first; each hit
     * carries an FTS snippet with `[`/`]` match markers.
     */
    fun searchPaging(
        query: String,
        category: String?,
        needsReviewOnly: Boolean,
        dateFromMillis: Long?,
        dateToMillis: Long?,
        tagId: Long?,
        hasAmountOnly: Boolean
    ): Flow<PagingData<SearchHit>>

    suspend fun getById(id: Long): Screenshot?

    suspend fun count(): Int

    /** Insert or replace; returns the row id. Syncs the FTS row. */
    suspend fun upsert(screenshot: Screenshot): Long

    /**
     * Scan-path insert for newly discovered media: IGNORE on
     * duplicate `mediaStoreId` (never REPLACE — that would mint a
     * new row id and orphan FTS/lines/tags keyed by the old one).
     * Returns the new row id, or -1 when the media id was already
     * indexed. Syncs the FTS row for inserted rows.
     */
    suspend fun insertNewFromScan(screenshot: Screenshot): Long

    /** Update an existing row; syncs the FTS row. */
    suspend fun update(screenshot: Screenshot)

    /**
     * Delete the row with all dependents (FTS entry, tag links,
     * OCR lines, extracted fields). Used for internal cleanup
     * (e.g. source file gone); the media id is NOT remembered.
     */
    suspend fun delete(id: Long)

    /**
     * User-initiated "Remove from SnapSort": like [delete], plus
     * records the media id so rescans skip this file forever
     * (cleared only by [deleteAllData]). Original file untouched.
     */
    suspend fun removeFromIndex(id: Long)

    /**
     * Wipes the whole library index (screenshots, FTS, OCR lines,
     * extracted fields, tag links) in one transaction. Original
     * files in MediaStore are never touched.
     */
    suspend fun deleteAllData()

    suspend fun setFavorite(id: Long, isFavorite: Boolean)

    suspend fun setArchived(id: Long, isArchived: Boolean)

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

    /**
     * Persist an automatic classification verdict (status + folder
     * + confidence) and re-index the folder name in FTS, in one
     * transaction. Clears any user-correction flag (classifier
     * writes must only target uncorrected rows).
     */
    suspend fun applyClassification(
        id: Long,
        category: ScreenshotCategory?,
        folderId: Long?,
        confidence: Float,
        needsReview: Boolean
    )

    /**
     * Persist a manual correction: [category] and/or [folderId]
     * chosen by the user. Sets the user-correction flag so
     * automatic classification (including rescans and OCR
     * reprocessing) never overwrites it. A null [folderId] with a
     * non-null [category] resolves to the category's built-in
     * folder. Confidence is recorded as 1.0.
     */
    suspend fun applyUserCorrection(
        id: Long,
        category: ScreenshotCategory?,
        folderId: Long?
    )

    fun observeOcrLines(screenshotId: Long): Flow<List<OcrLine>>

    suspend fun ocrLinesFor(screenshotId: Long): List<OcrLine>
}
