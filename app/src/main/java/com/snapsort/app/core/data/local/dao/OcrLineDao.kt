package com.snapsort.app.core.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.snapsort.app.core.data.local.entity.OcrLineEntity
import kotlinx.coroutines.flow.Flow

/** OCR line queries (bounding boxes for search highlighting). */
@Dao
interface OcrLineDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: OcrLineEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<OcrLineEntity>)

    @Query("SELECT * FROM ocr_lines WHERE screenshotId = :screenshotId ORDER BY blockIndex ASC, lineIndex ASC, top ASC, left ASC")
    fun observeForScreenshot(screenshotId: Long): Flow<List<OcrLineEntity>>

    @Query("SELECT * FROM ocr_lines WHERE screenshotId = :screenshotId ORDER BY blockIndex ASC, lineIndex ASC, top ASC, left ASC")
    suspend fun getForScreenshot(screenshotId: Long): List<OcrLineEntity>

    @Query("DELETE FROM ocr_lines")
    suspend fun deleteAll()

    @Query("DELETE FROM ocr_lines WHERE screenshotId = :screenshotId")
    suspend fun deleteForScreenshot(screenshotId: Long)
}
