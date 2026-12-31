package com.snapsort.app.core.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.snapsort.app.core.data.local.entity.ScreenshotTag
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
    suspend fun attach(crossRef: ScreenshotTag)

    @Query("SELECT * FROM tags t INNER JOIN screenshot_tags st ON st.tagId = t.id WHERE st.screenshotId = :screenshotId ORDER BY t.name ASC")
    suspend fun getTagsForScreenshot(screenshotId: Long): List<TagEntity>

    /** Screenshots carrying [tagId] — used to refresh their FTS rows when the tag is deleted. */
    @Query("SELECT screenshotId FROM screenshot_tags WHERE tagId = :tagId")
    suspend fun getScreenshotIdsForTag(tagId: Long): List<Long>

    @Delete
    suspend fun delete(entity: TagEntity)

    @Query("DELETE FROM screenshot_tags WHERE screenshotId = :screenshotId AND tagId = :tagId")
    suspend fun detach(screenshotId: Long, tagId: Long)

    @Query("DELETE FROM screenshot_tags")
    suspend fun deleteAllLinks()

    @Query("DELETE FROM screenshot_tags WHERE screenshotId = :screenshotId")
    suspend fun deleteTagsForScreenshot(screenshotId: Long)

    /** Removes every link for [tagId] (no FK cascade exists on the join table). */
    @Query("DELETE FROM screenshot_tags WHERE tagId = :tagId")
    suspend fun deleteLinksForTag(tagId: Long)
}
