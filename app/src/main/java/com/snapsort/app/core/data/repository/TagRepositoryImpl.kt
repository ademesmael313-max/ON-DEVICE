package com.snapsort.app.core.data.repository

import com.snapsort.app.core.common.DefaultDispatcher
import com.snapsort.app.core.common.IoDispatcher
import com.snapsort.app.core.data.local.dao.TagDao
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

/** Room-backed [TagRepository]. */
class TagRepositoryImpl(
    private val tagDao: TagDao,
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
            val tag = tagDao.getById(id) ?: return@withContext
            tagDao.delete(tag)
        }
    }

    override suspend fun attachTag(screenshotId: Long, tagId: Long) {
        withContext(ioDispatcher) {
            tagDao.attach(ScreenshotTag(screenshotId = screenshotId, tagId = tagId))
        }
    }

    override suspend fun detachTag(screenshotId: Long, tagId: Long) {
        withContext(ioDispatcher) { tagDao.detach(screenshotId, tagId) }
    }

    override suspend fun tagsForScreenshot(screenshotId: Long): List<Tag> =
        withContext(ioDispatcher) {
            tagDao.getTagsForScreenshot(screenshotId).map { it.toDomain() }
        }
}
