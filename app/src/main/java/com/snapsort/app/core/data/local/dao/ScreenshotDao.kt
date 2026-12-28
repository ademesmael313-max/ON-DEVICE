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

    @Update
    suspend fun update(entity: ScreenshotEntity)

    @Delete
    suspend fun delete(entity: ScreenshotEntity)

    @Query("SELECT * FROM screenshots ORDER BY dateTakenMillis DESC")
    fun observeAll(): Flow<List<ScreenshotEntity>>

    @Query("SELECT * FROM screenshots ORDER BY dateTakenMillis DESC")
    fun pagingAll(): PagingSource<Int, ScreenshotEntity>

    @Query("SELECT * FROM screenshots WHERE folderId = :folderId ORDER BY dateTakenMillis DESC")
    fun observeByFolder(folderId: Long): Flow<List<ScreenshotEntity>>

    @Query("SELECT * FROM screenshots WHERE folderId = :folderId ORDER BY dateTakenMillis DESC")
    fun pagingByFolder(folderId: Long): PagingSource<Int, ScreenshotEntity>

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

    @Query("DELETE FROM screenshots WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE screenshots SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun updateFavorite(id: Long, isFavorite: Boolean)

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

    @Query("UPDATE screenshots SET category = :category, folderId = :folderId WHERE id = :id")
    suspend fun updateCategory(id: Long, category: String?, folderId: Long?)
}

/** Projection pairing a row id with its MediaStore id (scan cleanup). */
data class ScreenshotIdMapping(
    val id: Long,
    val mediaStoreId: Long
)
