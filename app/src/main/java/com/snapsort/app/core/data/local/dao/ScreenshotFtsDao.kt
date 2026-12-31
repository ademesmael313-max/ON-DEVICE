package com.snapsort.app.core.data.local.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.snapsort.app.core.data.local.entity.ScreenshotEntity
import com.snapsort.app.core.data.local.entity.ScreenshotFts
import kotlinx.coroutines.flow.Flow

/**
 * Full-text search over [ScreenshotFts]. User input is sanitized by
 * [buildFtsQuery] before it reaches MATCH, so FTS syntax characters
 * in the query can never break the query or leak into SQL.
 */
@Dao
interface ScreenshotFtsDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: ScreenshotFts)

    @Query("DELETE FROM screenshots_fts")
    suspend fun clearAll()

    @Query("DELETE FROM screenshots_fts WHERE rowid = :screenshotId")
    suspend fun deleteByScreenshotId(screenshotId: Long)

    @Query(
        "SELECT s.* FROM screenshots s " +
            "INNER JOIN screenshots_fts f ON f.rowid = s.id " +
            "WHERE screenshots_fts MATCH :ftsQuery ORDER BY s.dateTakenMillis DESC"
    )
    fun search(ftsQuery: String): Flow<List<ScreenshotEntity>>

    @Query(
        "SELECT s.* FROM screenshots s " +
            "INNER JOIN screenshots_fts f ON f.rowid = s.id " +
            "WHERE screenshots_fts MATCH :ftsQuery ORDER BY s.dateTakenMillis DESC"
    )
    suspend fun searchOnce(ftsQuery: String): List<ScreenshotEntity>

    @Query(
        "SELECT s.* FROM screenshots s " +
            "INNER JOIN screenshots_fts f ON f.rowid = s.id " +
            "WHERE screenshots_fts MATCH :ftsQuery ORDER BY s.dateTakenMillis DESC"
    )
    fun pagingSearch(ftsQuery: String): PagingSource<Int, ScreenshotEntity>

    /**
 * Paged FTS search with filters (category / needs-review, date
 * range, tag, has-amount). [ScreenshotSearchRow.snippet] comes
 * from FTS5 `snippet()` over the OCR text column (index 0),
 * with `[`/`]` markers for UI highlighting.
     */
    @Query(
        "SELECT s.*, snippet(screenshots_fts, '[', ']', '...', 0, 12) AS snippet " +
            "FROM screenshots s " +
            "INNER JOIN screenshots_fts f ON f.rowid = s.id " +
            "WHERE screenshots_fts MATCH :ftsQuery " +
        "AND (CAST(:needsReviewOnly AS INTEGER) = 0 OR s.isNeedsReview = 1) " +
            "AND (CAST(:needsReviewOnly AS INTEGER) = 1 OR :category IS NULL OR s.category = :category) " +
            "AND (:dateFromMillis IS NULL OR s.dateTakenMillis >= :dateFromMillis) " +
            "AND (:dateToMillis IS NULL OR s.dateTakenMillis < :dateToMillis) " +
            "AND (:tagId IS NULL OR EXISTS (SELECT 1 FROM screenshot_tags st " +
            "WHERE st.screenshotId = s.id AND st.tagId = :tagId)) " +
            "AND (CAST(:hasAmountOnly AS INTEGER) = 0 OR EXISTS " +
            "(SELECT 1 FROM extracted_fields ef WHERE ef.screenshotId = s.id AND ef.type = 'AMOUNT')) " +
            "AND s.isArchived = 0 " +
            "ORDER BY s.dateTakenMillis DESC"
    )
    fun pagingSearchFiltered(
        ftsQuery: String,
        category: String?,
        needsReviewOnly: Boolean,
        dateFromMillis: Long?,
        dateToMillis: Long?,
        tagId: Long?,
        hasAmountOnly: Boolean
    ): PagingSource<Int, ScreenshotSearchRow>

    /** Same filters without FTS (blank-query filtered browsing). */
    @Query(
        "SELECT s.*, '' AS snippet FROM screenshots s " +
            "WHERE 1 = 1 " +
        "AND (CAST(:needsReviewOnly AS INTEGER) = 0 OR s.isNeedsReview = 1) " +
            "AND (CAST(:needsReviewOnly AS INTEGER) = 1 OR :category IS NULL OR s.category = :category) " +
            "AND (:dateFromMillis IS NULL OR s.dateTakenMillis >= :dateFromMillis) " +
            "AND (:dateToMillis IS NULL OR s.dateTakenMillis < :dateToMillis) " +
            "AND (:tagId IS NULL OR EXISTS (SELECT 1 FROM screenshot_tags st " +
            "WHERE st.screenshotId = s.id AND st.tagId = :tagId)) " +
            "AND (CAST(:hasAmountOnly AS INTEGER) = 0 OR EXISTS " +
            "(SELECT 1 FROM extracted_fields ef WHERE ef.screenshotId = s.id AND ef.type = 'AMOUNT')) " +
            "AND s.isArchived = 0 " +
            "ORDER BY s.dateTakenMillis DESC"
    )
    fun pagingFiltered(
        category: String?,
        needsReviewOnly: Boolean,
        dateFromMillis: Long?,
        dateToMillis: Long?,
        tagId: Long?,
        hasAmountOnly: Boolean
    ): PagingSource<Int, ScreenshotSearchRow>
}

/** One search result row: the screenshot plus its FTS snippet. */
data class ScreenshotSearchRow(
    @Embedded val entity: ScreenshotEntity,
    val snippet: String
)

/**
 * Builds a safe FTS5 MATCH expression from raw user input.
 * Keeps letters, digits, and spaces; drops FTS operators
 * (" * : ^ etc.); emits each token as a bare prefix term
 * (`coff*`) joined by AND. Bare terms matter: a quoted
 * `"coff"*` is a phrase prefix and does NOT match the token
 * "coffee", while `coff*` does. Tokens without any letter or
 * digit (pure punctuation/symbols) are dropped — they tokenize
 * to nothing under unicode61 and would produce an invalid
 * MATCH. Returns null when there is nothing searchable.
 */
fun buildFtsQuery(raw: String): String? {
    val tokens = raw
        .replace(Regex("[\"*:^()\\-\\+@]"), " ")
        .split(Regex("\\s+"))
        .map { it.trim() }
        .filter { token -> token.isNotEmpty() && token.any { it.isLetterOrDigit() } }
    if (tokens.isEmpty()) return null
    return tokens.joinToString(separator = " AND ") { "$it*" }
}
