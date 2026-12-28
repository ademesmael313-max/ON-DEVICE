package com.snapsort.app.core.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.snapsort.app.core.data.local.entity.ExtractedFieldEntity
import kotlinx.coroutines.flow.Flow

/** Extracted-field queries (structured values from OCR text). */
@Dao
interface ExtractedFieldDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ExtractedFieldEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<ExtractedFieldEntity>)

    @Query("SELECT * FROM extracted_fields WHERE screenshotId = :screenshotId ORDER BY type ASC, value ASC")
    fun observeForScreenshot(screenshotId: Long): Flow<List<ExtractedFieldEntity>>

    @Query("SELECT * FROM extracted_fields WHERE screenshotId = :screenshotId ORDER BY type ASC, value ASC")
    suspend fun getForScreenshot(screenshotId: Long): List<ExtractedFieldEntity>

    @Query("DELETE FROM extracted_fields WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM extracted_fields")
    suspend fun deleteAll()

    @Query("DELETE FROM extracted_fields WHERE screenshotId = :screenshotId")
    suspend fun deleteForScreenshot(screenshotId: Long)
}
