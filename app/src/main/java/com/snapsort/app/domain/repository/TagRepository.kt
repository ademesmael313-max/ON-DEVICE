package com.snapsort.app.domain.repository

import com.snapsort.app.domain.model.Tag
import kotlinx.coroutines.flow.Flow

/** Tag data access. */
interface TagRepository {

    fun observeAll(): Flow<List<Tag>>

    /** Create a tag; returns its row id. */
    suspend fun create(name: String, colorArgb: Int): Long

    suspend fun delete(id: Long)

    suspend fun attachTag(screenshotId: Long, tagId: Long)

    suspend fun detachTag(screenshotId: Long, tagId: Long)

    suspend fun tagsForScreenshot(screenshotId: Long): List<Tag>
}
