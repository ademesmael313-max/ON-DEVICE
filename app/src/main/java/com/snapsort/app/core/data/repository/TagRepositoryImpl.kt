package com.snapsort.app.core.data.repository

import androidx.room.withTransaction
import com.snapsort.app.core.common.DefaultDispatcher
import com.snapsort.app.core.common.IoDispatcher
import com.snapsort.app.core.data.local.SnapSortDatabase
import com.snapsort.app.core.data.local.dao.FolderDao
import com.snapsort.app.core.data.local.dao.ScreenshotDao
import com.snapsort.app.core.data.local.dao.ScreenshotFtsDao
import com.snapsort.app.core.data.local.dao.TagDao
import com.snapsort.app.core.data.local.entity.ScreenshotFts
import com.snapsort.app.core.data.local.entity.ScreenshotTag
import com.snapsort.app.core.data.local.entity.TagEntity
import com.snapsort.app.core.data.local.entity.toDomain
import com.snapsort.app.domain.model.Tag
import com.snapsort.app.domain.repository.TagRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Room-backed [TagRepository].
 *
 * Tag membership is part of the searchable text, so every
 * attach/detach/delete rewrites the affected screenshots' FTS
 * rows **in the same transaction** as the tag change: a tag
 * becomes searchable (or stops matching) atomically with the
 * change itself, never eventually. Deleting a tag refreshes
 * every screenshot that carried it.
 */
class TagRepositoryImpl(
    private val database: SnapSortDatabase,
    private val screenshotDao: ScreenshotDao,
    private val tagDao: TagDao,
    private val ftsDao: ScreenshotFtsDao,
    private val folderDao: FolderDao,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher
) : TagRepository {

    override fun observeAll(): Flow<List<Tag>> =
        tagDao.observeAll()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(defaultDispatcher)

    override suspend fun create(name: String, colorArgb: Int): Long =
        withContext(ioDispatcher) {
            tagDao.insert(
                TagEntity(
                    name = name,
                    colorArgb = colorArgb,
                    createdAtMillis = System.currentTimeMillis()
                )
            )
        }

    override suspend fun delete(id: Long) {
        withContext(ioDispatcher) {
            database.withTransaction {
                val tag = tagDao.getById(id) ?: return@withTransaction
                // Capture carriers before the delete (links cascade
                // away with the tag), then refresh their FTS rows.
                val affectedIds = tagDao.getScreenshotIdsForTag(id)
                tagDao.deleteLinksForTag(id)
                tagDao.delete(tag)
                affectedIds.forEach { refreshFts(it) }
            }
        }
    }

    override suspend fun attachTag(screenshotId: Long, tagId: Long) {
        withContext(ioDispatcher) {
            database.withTransaction {
                tagDao.attach(ScreenshotTag(screenshotId = screenshotId, tagId = tagId))
                refreshFts(screenshotId)
            }
        }
    }

    override suspend fun detachTag(screenshotId: Long, tagId: Long) {
        withContext(ioDispatcher) {
            database.withTransaction {
                tagDao.detach(screenshotId, tagId)
                refreshFts(screenshotId)
            }
        }
    }

    override suspend fun tagsForScreenshot(screenshotId: Long): List<Tag> =
        withContext(ioDispatcher) {
            tagDao.getTagsForScreenshot(screenshotId).map { it.toDomain() }
        }

    /**
     * Rebuilds one screenshot's FTS row from its current OCR text,
     * tag names, and folder name. Must be called inside a
     * transaction so the FTS row and the tag change commit (or
     * roll back) together. Mirrors the builder in
     * ScreenshotRepositoryImpl.
     */
    private suspend fun refreshFts(screenshotId: Long) {
        val entity = screenshotDao.getById(screenshotId) ?: return
        val tagNames = tagDao.getTagsForScreenshot(screenshotId)
            .joinToString(separator = " ") { it.name }
        val folderName = entity.folderId?.let { folderDao.getById(it)?.name } ?: ""
        ftsDao.upsert(
            ScreenshotFts(
                rowid = entity.id,
                ocrText = entity.ocrText,
                tagsText = tagNames,
                folderName = folderName
            )
        )
    }
}
