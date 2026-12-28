package com.snapsort.app.core.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.snapsort.app.core.data.local.entity.ScreenshotTagCrossRef
import com.snapsort.app.core.data.local.entity.TagEntity
import kotlinx.coroutines.flow.Flow

/** Tag queries. */
@Dao
interface TagDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: TagEntity): Long

    @Query("SELECT * FROM tags ORDER BY name ASC")
    fun observeAll(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TagEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun attach(crossRef: ScreenshotTagCrossRef)

    @Query("SELECT * FROM tags t INNER JOIN screenshot_tags st ON st.tagId = t.id WHERE st.screenshotId = :screenshotId ORDER BY t.name ASC")
    suspend fun getTagsForScreenshot(screenshotId: Long): List<TagEntity>
}
