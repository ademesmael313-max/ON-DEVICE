package com.snapsort.app.core.data.local.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.snapsort.app.core.data.local.entity.ScreenshotEntity
import kotlinx.coroutines.flow.Flow

/**
 * Screenshot queries. All disk work runs off the main thread via
 * Room. Lists are exposed as [Flow] for reactive screens and as
 * [PagingSource] for large libraries (5,000+ rows): Paging loads
 * windows on demand instead of materializing the whole table.
 */
@Dao
interface ScreenshotDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ScreenshotEntity): Long

    /**
     * Scan-path insert: a duplicate `mediaStoreId` (unique index)
     * is IGNORED instead of REPLACEd — REPLACE would mint a new
     * row id, orphaning the FTS/lines/tags rows keyed by the old
     * one and resetting OCR state. Returns the new row id, or -1
     * when the media id was already indexed.
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entity: ScreenshotEntity): Long

    @Update
    suspend fun update(entity: ScreenshotEntity)

    @Delete
    suspend fun delete(entity: ScreenshotEntity)

    @Query("SELECT * FROM screenshots ORDER BY dateTakenMillis DESC")
    fun observeAll(): Flow<List<ScreenshotEntity>>

    /** Recent (Home) excludes archived items; folder grids include all. */
    @Query("SELECT * FROM screenshots WHERE isArchived = 0 ORDER BY dateTakenMillis DESC")
    fun pagingAll(): PagingSource<Int, ScreenshotEntity>

    @Query("SELECT * FROM screenshots WHERE isArchived = 0 ORDER BY dateTakenMillis DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<ScreenshotEntity>>

    @Query("SELECT COUNT(*) FROM screenshots WHERE isArchived = 0")
    fun observeCount(): Flow<Int>

    @Query("SELECT * FROM screenshots WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<ScreenshotEntity?>

    @Query("SELECT * FROM screenshots WHERE folderId = :folderId ORDER BY dateTakenMillis DESC")
    fun observeByFolder(folderId: Long): Flow<List<ScreenshotEntity>>

    @Query("SELECT * FROM screenshots WHERE folderId = :folderId ORDER BY dateTakenMillis DESC")
    fun pagingByFolder(folderId: Long): PagingSource<Int, ScreenshotEntity>

    @Query(
        "SELECT * FROM screenshots WHERE folderId = :folderId " +
            "AND (:favoritesOnly = 0 OR isFavorite = 1) " +
            "AND (:hasTextOnly = 0 OR ocrStatus = 'DONE') " +
            "ORDER BY dateTakenMillis DESC"
    )
    fun pagingByFolderNewest(
        folderId: Long,
        favoritesOnly: Boolean,
        hasTextOnly: Boolean
    ): PagingSource<Int, ScreenshotEntity>

    @Query(
        "SELECT * FROM screenshots WHERE folderId = :folderId " +
            "AND (:favoritesOnly = 0 OR isFavorite = 1) " +
            "AND (:hasTextOnly = 0 OR ocrStatus = 'DONE') " +
            "ORDER BY dateTakenMillis ASC"
    )
    fun pagingByFolderOldest(
        folderId: Long,
        favoritesOnly: Boolean,
        hasTextOnly: Boolean
    ): PagingSource<Int, ScreenshotEntity>

    @Query(
        "SELECT * FROM screenshots WHERE folderId = :folderId " +
            "AND (:favoritesOnly = 0 OR isFavorite = 1) " +
            "AND (:hasTextOnly = 0 OR ocrStatus = 'DONE') " +
            "ORDER BY displayName ASC, dateTakenMillis DESC"
    )
    fun pagingByFolderName(
        folderId: Long,
        favoritesOnly: Boolean,
        hasTextOnly: Boolean
    ): PagingSource<Int, ScreenshotEntity>

    @Query(
        "SELECT * FROM screenshots WHERE folderId = :folderId " +
            "AND (:favoritesOnly = 0 OR isFavorite = 1) " +
            "AND (:hasTextOnly = 0 OR ocrStatus = 'DONE') " +
            "ORDER BY fileSizeBytes DESC, dateTakenMillis DESC"
    )
    fun pagingByFolderSize(
        folderId: Long,
        favoritesOnly: Boolean,
        hasTextOnly: Boolean
    ): PagingSource<Int, ScreenshotEntity>

    @Query("SELECT * FROM screenshots WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ScreenshotEntity?

    @Query("SELECT COUNT(*) FROM screenshots")
    suspend fun count(): Int

    @Query("SELECT id, mediaStoreId FROM screenshots")
    suspend fun getIdMediaIdMappings(): List<ScreenshotIdMapping>

    @Query("SELECT mediaStoreId FROM screenshots")
    suspend fun getAllMediaStoreIds(): List<Long>

    @Query("SELECT * FROM screenshots WHERE mediaStoreId = :mediaStoreId LIMIT 1")
    suspend fun getByMediaStoreId(mediaStoreId: Long): ScreenshotEntity?

    @Query("DELETE FROM screenshots")
    suspend fun deleteAllRows()

    @Query("DELETE FROM screenshots WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE screenshots SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun updateFavorite(id: Long, isFavorite: Boolean)

    @Query("UPDATE screenshots SET isArchived = :isArchived WHERE id = :id")
    suspend fun updateArchived(id: Long, isArchived: Boolean)

    @Query(
        "UPDATE screenshots SET ocrText = :ocrText, ocrLanguage = :ocrLanguage, " +
            "ocrStatus = :ocrStatus, scannedAtMillis = :scannedAtMillis WHERE id = :id"
    )
    suspend fun updateOcrResult(
        id: Long,
        ocrText: String,
        ocrLanguage: String?,
        ocrStatus: String,
        scannedAtMillis: Long?
    )

    @Query(
        "SELECT * FROM screenshots WHERE ocrStatus IN (:statuses) " +
            "AND ocrAttempts < :maxAttempts ORDER BY dateTakenMillis DESC LIMIT :limit"
    )
    suspend fun getPendingOcr(
        statuses: List<String>,
        maxAttempts: Int,
        limit: Int
    ): List<ScreenshotEntity>

    @Query(
        "SELECT COUNT(*) FROM screenshots WHERE ocrStatus IN (:statuses) " +
            "AND ocrAttempts < :maxAttempts"
    )
    suspend fun countPendingOcr(statuses: List<String>, maxAttempts: Int): Int

    @Query("UPDATE screenshots SET ocrStatus = 'PENDING' WHERE ocrStatus = 'PROCESSING'")
    suspend fun resetProcessingToPending()

    /**
     * Atomic OCR claim: flips PENDING/FAILED -> PROCESSING (with
     * the next attempt number) in one UPDATE. Returns rows
     * affected: 1 = this caller owns the row, 0 = another worker
     * claimed it first and this caller must skip the row. Prevents
     * one-time and periodic OCR workers from processing the same
     * screenshot twice concurrently.
     */
    @Query(
        "UPDATE screenshots SET ocrStatus = 'PROCESSING', ocrAttempts = :attempts " +
            "WHERE id = :id AND ocrStatus IN ('PENDING', 'FAILED')"
    )
    suspend fun claimForOcr(id: Long, attempts: Int): Int

    /**
     * One-time recovery for rows exhausted to FAILED by an older
     * OCR build: back to PENDING with a fresh attempt budget so
     * the fixed pipeline retries them. Called at most once per
     * recovery version (guarded by a preference flag in OcrQueue).
     */
    @Query("UPDATE screenshots SET ocrStatus = 'PENDING', ocrAttempts = 0 WHERE ocrStatus = 'FAILED'")
    suspend fun resetFailedToPending()

    @Query("UPDATE screenshots SET ocrStatus = :ocrStatus, ocrAttempts = :attempts WHERE id = :id")
    suspend fun updateOcrStatus(id: Long, ocrStatus: String, attempts: Int)

    @Query(
        "UPDATE screenshots SET ocrText = :ocrText, ocrLanguage = :ocrLanguage, " +
            "ocrStatus = :ocrStatus, scannedAtMillis = :scannedAtMillis, " +
            "ocrAttempts = :attempts WHERE id = :id"
    )
    suspend fun updateOcrResultWithAttempts(
        id: Long,
        ocrText: String,
        ocrLanguage: String?,
        ocrStatus: String,
        scannedAtMillis: Long?,
        attempts: Int
    )

    @Query("UPDATE screenshots SET category = :category, folderId = :folderId WHERE id = :id")
    suspend fun updateCategory(id: Long, category: String?, folderId: Long?)

    /**
     * Persists a classification verdict. The user-correction flag is
     * the [userCorrected] parameter: classifier writes pass 0,
     * manual corrections pass 1 and are then untouchable by
     * automatic reclassification (even across rescans).
     */
    @Query(
        "UPDATE screenshots SET category = :category, folderId = :folderId, " +
            "categoryConfidence = :confidence, isNeedsReview = :needsReview, " +
            "isUserCorrected = :userCorrected WHERE id = :id"
    )
    suspend fun updateClassification(
        id: Long,
        category: String?,
        folderId: Long?,
        confidence: Float,
        needsReview: Boolean,
        userCorrected: Boolean
    )

    /**
     * DONE screenshots the classifier has not filed yet: never
     * user-corrected (corrections always win), no category and not
     * already parked in Needs review. Newest first, like OCR.
     */
    @Query(
        "SELECT * FROM screenshots WHERE ocrStatus = 'DONE' " +
            "AND isUserCorrected = 0 AND category IS NULL AND isNeedsReview = 0 " +
            "ORDER BY dateTakenMillis DESC LIMIT :limit"
    )
    suspend fun getUnclassified(limit: Int): List<ScreenshotEntity>

    @Query(
        "SELECT COUNT(*) FROM screenshots WHERE ocrStatus = 'DONE' " +
            "AND isUserCorrected = 0 AND category IS NULL AND isNeedsReview = 0"
    )
    suspend fun countUnclassified(): Int

    /**
     * DONE, never user-corrected screenshots in id order — the
     * "apply rules to existing" sweep pages through these.
     * User-corrected rows are excluded in SQL (corrections win),
     * and re-checked in code before any write.
     */
    @Query(
        "SELECT * FROM screenshots WHERE ocrStatus = 'DONE' " +
            "AND isUserCorrected = 0 ORDER BY id ASC LIMIT :limit OFFSET :offset"
    )
    suspend fun getDoneForRules(limit: Int, offset: Int): List<ScreenshotEntity>

    /** Live rule-builder preview: TEXT_CONTAINS matches, newest first. */
    @Query(
        "SELECT * FROM screenshots WHERE ocrStatus = 'DONE' AND isUserCorrected = 0 " +
            "AND ocrText LIKE '%' || :keyword || '%' ESCAPE '\' " +
            "ORDER BY dateTakenMillis DESC LIMIT :limit"
    )
    suspend fun previewTextContains(keyword: String, limit: Int): List<ScreenshotEntity>

    @Query(
        "SELECT COUNT(*) FROM screenshots WHERE ocrStatus = 'DONE' AND isUserCorrected = 0 " +
            "AND ocrText LIKE '%' || :keyword || '%' ESCAPE '\'"
    )
    suspend fun countTextContains(keyword: String): Int

    /** Live rule-builder preview: AMOUNT_ABOVE matches, newest first. */
    @Query(
        "SELECT * FROM screenshots WHERE ocrStatus = 'DONE' AND isUserCorrected = 0 " +
            "AND EXISTS (SELECT 1 FROM extracted_fields ef " +
            "WHERE ef.screenshotId = screenshots.id AND ef.type = 'AMOUNT' " +
            "AND CAST(ef.value AS REAL) > :threshold) " +
            "ORDER BY dateTakenMillis DESC LIMIT :limit"
    )
    suspend fun previewAmountAbove(threshold: Double, limit: Int): List<ScreenshotEntity>

    @Query(
        "SELECT COUNT(*) FROM screenshots WHERE ocrStatus = 'DONE' AND isUserCorrected = 0 " +
            "AND EXISTS (SELECT 1 FROM extracted_fields ef " +
            "WHERE ef.screenshotId = screenshots.id AND ef.type = 'AMOUNT' " +
            "AND CAST(ef.value AS REAL) > :threshold)"
    )
    suspend fun countAmountAbove(threshold: Double): Int
}

/** Projection pairing a row id with its MediaStore id (scan cleanup). */
data class ScreenshotIdMapping(
    val id: Long,
    val mediaStoreId: Long
)
