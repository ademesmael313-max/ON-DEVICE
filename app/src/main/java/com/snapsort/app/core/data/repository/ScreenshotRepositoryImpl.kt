package com.snapsort.app.core.data.repository

import com.snapsort.app.core.common.DefaultDispatcher
import com.snapsort.app.core.common.IoDispatcher
import com.snapsort.app.core.data.local.dao.ScreenshotDao
import com.snapsort.app.core.data.local.dao.ScreenshotFtsDao
import com.snapsort.app.core.data.local.dao.buildFtsQuery
import com.snapsort.app.core.data.local.entity.toDomain
import com.snapsort.app.domain.model.Screenshot
import com.snapsort.app.domain.repository.ScreenshotRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Room-backed [ScreenshotRepository]. All disk work is confined to
 * [IoDispatcher]; mapping runs on [DefaultDispatcher].
 */
class ScreenshotRepositoryImpl(
    private val screenshotDao: ScreenshotDao,
    private val ftsDao: ScreenshotFtsDao,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher
) : ScreenshotRepository {

    override fun observeAll(): Flow<List<Screenshot>> =
        screenshotDao.observeAll()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(defaultDispatcher)

    override fun observeByFolder(folderId: Long): Flow<List<Screenshot>> =
        screenshotDao.observeByFolder(folderId)
            .map { list -> list.map { it.toDomain() } }
            .flowOn(defaultDispatcher)

    override fun search(query: String): Flow<List<Screenshot>> {
        val ftsQuery = buildFtsQuery(query)
        if (ftsQuery == null) {
            // Nothing searchable: emit an empty list rather than
            // running an invalid MATCH.
            return kotlinx.coroutines.flow.flowOf(emptyList())
        }
        return ftsDao.search(ftsQuery)
            .map { list -> list.map { it.toDomain() } }
            .flowOn(defaultDispatcher)
    }

    override suspend fun getById(id: Long): Screenshot? =
        withContext(ioDispatcher) { screenshotDao.getById(id)?.toDomain() }

    override suspend fun count(): Int =
        withContext(ioDispatcher) { screenshotDao.count() }
}
