package com.snapsort.app.core.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.snapsort.app.core.data.local.entity.FolderEntity
import kotlinx.coroutines.flow.Flow

/** Folder queries. */
@Dao
interface FolderDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: FolderEntity): Long

    @Query("SELECT * FROM folders ORDER BY sortOrder ASC, name ASC")
    fun observeAll(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): FolderEntity?

    @Query("SELECT COUNT(*) FROM folders")
    suspend fun count(): Int

    @Query(
        "SELECT f.*, COUNT(s.id) AS screenshotCount FROM folders f " +
            "LEFT JOIN screenshots s ON s.folderId = f.id " +
            "GROUP BY f.id ORDER BY f.sortOrder ASC, f.name ASC"
    )
    fun observeAllWithCounts(): Flow<List<FolderWithCount>>

    @Update
    suspend fun update(entity: FolderEntity)

    @Delete
    suspend fun delete(entity: FolderEntity)

    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM folders WHERE isBuiltIn = 1 ORDER BY sortOrder ASC")
    suspend fun getBuiltIns(): List<FolderEntity>
}

/** Projection for folder lists with screenshot counts. */
data class FolderWithCount(
    val id: Long,
    val name: String,
    val iconName: String,
    val colorArgb: Int,
    val isBuiltIn: Boolean,
    val sortOrder: Int,
    val createdAtMillis: Long,
    val screenshotCount: Int
)
