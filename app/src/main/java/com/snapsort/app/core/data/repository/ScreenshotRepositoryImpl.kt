package com.snapsort.app.core.data.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import androidx.room.withTransaction
import com.snapsort.app.core.common.DefaultDispatcher
import com.snapsort.app.core.common.IoDispatcher
import com.snapsort.app.core.data.local.SnapSortDatabase
import com.snapsort.app.core.data.local.dao.ExtractedFieldDao
import com.snapsort.app.core.data.local.dao.FolderDao
import com.snapsort.app.core.data.local.dao.OcrLineDao
import com.snapsort.app.core.data.local.dao.ScreenshotDao
import com.snapsort.app.core.data.local.dao.ScreenshotFtsDao
import com.snapsort.app.core.data.local.dao.TagDao
import com.snapsort.app.core.data.local.dao.RemovedMediaDao
import com.snapsort.app.core.data.local.dao.buildFtsQuery
import com.snapsort.app.core.data.local.entity.ScreenshotEntity
import com.snapsort.app.core.data.local.entity.RemovedMediaEntity
import com.snapsort.app.core.data.local.entity.ScreenshotFts
import com.snapsort.app.core.data.local.entity.toEntity
import com.snapsort.app.core.data.local.entity.toDomain
import com.snapsort.app.domain.model.OcrLine
import com.snapsort.app.domain.model.OcrResult
import com.snapsort.app.domain.model.OcrStatus
import com.snapsort.app.core.data.local.BuiltInFolders
import com.snapsort.app.domain.model.Screenshot
import com.snapsort.app.domain.model.ScreenshotCategory
import com.snapsort.app.domain.model.ScreenshotSort
import com.snapsort.app.domain.model.SearchHit
import com.snapsort.app.domain.repository.ScreenshotRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Room-backed [ScreenshotRepository].
 *
 * Every write runs inside [SnapSortDatabase.withTransaction] together
 * with its FTS5 index update, so the `screenshots` table and the
 * `screenshots_fts` virtual table can never drift apart. Disk work
 * is confined to [IoDispatcher]; mapping runs on [DefaultDispatcher].
 */
class ScreenshotRepositoryImpl(
    private val database: SnapSortDatabase,
    private val screenshotDao: ScreenshotDao,
    private val ftsDao: ScreenshotFtsDao,
    private val tagDao: TagDao,
    private val folderDao: FolderDao,
    private val ocrLineDao: OcrLineDao,
    private val extractedFieldDao: ExtractedFieldDao,
    private val removedMediaDao: RemovedMediaDao,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher
) : ScreenshotRepository {

    override fun observeAll(): Flow<List<Screenshot>> =
        screenshotDao.observeAll()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(defaultDispatcher)

    override fun observeRecent(limit: Int): Flow<List<Screenshot>> =
        screenshotDao.observeRecent(limit)
            .map { list -> list.map { it.toDomain() } }
            .flowOn(defaultDispatcher)

    override fun observeCount(): Flow<Int> =
        screenshotDao.observeCount().flowOn(defaultDispatcher)

    override fun observeById(id: Long): Flow<Screenshot?> =
        screenshotDao.observeById(id)
            .map { entity -> entity?.toDomain() }
            .flowOn(defaultDispatcher)

    override fun pagingAll(): Flow<PagingData<Screenshot>> =
        Pager(PagingConfig(pageSize = PAGE_SIZE, initialLoadSize = PAGE_SIZE * 2)) {
            screenshotDao.pagingAll()
        }.flow
            .map { pagingData -> pagingData.map { it.toDomain() } }
            .flowOn(ioDispatcher)

    override fun pagingByFolder(
        folderId: Long,
        sort: ScreenshotSort,
        favoritesOnly: Boolean,
        hasTextOnly: Boolean
    ): Flow<PagingData<Screenshot>> =
        Pager(PagingConfig(pageSize = PAGE_SIZE, initialLoadSize = PAGE_SIZE * 2)) {
            when (sort) {
                ScreenshotSort.NEWEST_FIRST -> screenshotDao.pagingByFolderNewest(
                    folderId, favoritesOnly, hasTextOnly
                )
                ScreenshotSort.OLDEST_FIRST -> screenshotDao.pagingByFolderOldest(
                    folderId, favoritesOnly, hasTextOnly
                )
                ScreenshotSort.NAME -> screenshotDao.pagingByFolderName(
                    folderId, favoritesOnly, hasTextOnly
                )
                ScreenshotSort.SIZE_LARGEST_FIRST -> screenshotDao.pagingByFolderSize(
                    folderId, favoritesOnly, hasTextOnly
                )
            }
        }.flow
            .map { pagingData -> pagingData.map { it.toDomain() } }
            .flowOn(ioDispatcher)

    override fun observeByFolder(folderId: Long): Flow<List<Screenshot>> =
        screenshotDao.observeByFolder(folderId)
            .map { list -> list.map { it.toDomain() } }
            .flowOn(defaultDispatcher)

    override fun search(query: String): Flow<List<Screenshot>> {
        val ftsQuery = buildFtsQuery(query)
        if (ftsQuery == null) {
            // Nothing searchable: emit an empty list rather than
            // running an invalid MATCH.
            return flowOf(emptyList())
        }
        return ftsDao.search(ftsQuery)
            .map { list -> list.map { it.toDomain() } }
            .flowOn(defaultDispatcher)
    }

    override fun searchPaging(
        query: String,
        category: String?,
        needsReviewOnly: Boolean,
        dateFromMillis: Long?,
        dateToMillis: Long?,
        tagId: Long?,
        hasAmountOnly: Boolean
    ): Flow<PagingData<SearchHit>> =
        Pager(PagingConfig(pageSize = PAGE_SIZE, initialLoadSize = PAGE_SIZE * 2)) {
            val ftsQuery = buildFtsQuery(query)
            val source = if (ftsQuery != null) {
                ftsDao.pagingSearchFiltered(
                    ftsQuery = ftsQuery,
                    category = category,
                    needsReviewOnly = needsReviewOnly,
                    dateFromMillis = dateFromMillis,
                    dateToMillis = dateToMillis,
                    tagId = tagId,
                    hasAmountOnly = hasAmountOnly
                )
            } else {
                ftsDao.pagingFiltered(
                    category = category,
                    needsReviewOnly = needsReviewOnly,
                    dateFromMillis = dateFromMillis,
                    dateToMillis = dateToMillis,
                    tagId = tagId,
                    hasAmountOnly = hasAmountOnly
                )
            }
            source
        }.flow
            .map { pagingData ->
                pagingData.map { row -> SearchHit(row.entity.toDomain(), row.snippet) }
            }
            .flowOn(ioDispatcher)

    override suspend fun getById(id: Long): Screenshot? =
        withContext(ioDispatcher) { screenshotDao.getById(id)?.toDomain() }

    override suspend fun count(): Int =
        withContext(ioDispatcher) { screenshotDao.count() }

    override suspend fun upsert(screenshot: Screenshot): Long =
        withContext(ioDispatcher) {
            val entity = screenshot.toEntity()
            database.withTransaction {
                val rowId = screenshotDao.insert(entity)
                // REPLACE may mint a new id when id == 0; index under
                // the id the row actually landed with.
                val indexed = if (entity.id == 0L) entity.copy(id = rowId) else entity
                ftsDao.upsert(ftsRowFor(indexed))
                rowId
            }
        }

    override suspend fun update(screenshot: Screenshot) {
        withContext(ioDispatcher) {
            val entity = screenshot.toEntity()
            database.withTransaction {
                screenshotDao.update(entity)
                ftsDao.upsert(ftsRowFor(entity))
            }
        }
    }

    override suspend fun insertNewFromScan(screenshot: Screenshot): Long =
        withContext(ioDispatcher) {
            val entity = screenshot.toEntity()
            database.withTransaction {
                val rowId = screenshotDao.insertIgnore(entity)
                if (rowId != -1L) {
                    ftsDao.upsert(ftsRowFor(entity.copy(id = rowId)))
                }
                rowId
            }
        }

    override suspend fun delete(id: Long) {
        withContext(ioDispatcher) {
            database.withTransaction { deleteRowWithDependents(id) }
        }
    }

    override suspend fun removeFromIndex(id: Long) {
        withContext(ioDispatcher) {
            database.withTransaction {
                // Remember the media id first (same transaction):
                // rescans skip it, so the removal survives forever.
                screenshotDao.getById(id)?.let { entity ->
                    removedMediaDao.insert(RemovedMediaEntity(entity.mediaStoreId))
                }
                deleteRowWithDependents(id)
            }
        }
    }

    /** Row + every dependent table, inside the caller's transaction. */
    private suspend fun deleteRowWithDependents(id: Long) {
        screenshotDao.deleteById(id)
        ftsDao.deleteByScreenshotId(id)
        tagDao.deleteTagsForScreenshot(id)
        ocrLineDao.deleteForScreenshot(id)
        extractedFieldDao.deleteForScreenshot(id)
    }

    override suspend fun deleteAllData() {
        withContext(ioDispatcher) {
            database.withTransaction {
                screenshotDao.deleteAllRows()
                ftsDao.clearAll()
                ocrLineDao.deleteAll()
                extractedFieldDao.deleteAll()
                tagDao.deleteAllLinks()
                removedMediaDao.clearAll()
            }
        }
    }

    override suspend fun setArchived(id: Long, isArchived: Boolean) {
        withContext(ioDispatcher) { screenshotDao.updateArchived(id, isArchived) }
    }

    override suspend fun setFavorite(id: Long, isFavorite: Boolean) {
        withContext(ioDispatcher) { screenshotDao.updateFavorite(id, isFavorite) }
    }

    override suspend fun updateOcrResult(
        id: Long,
        ocrText: String,
        ocrLanguage: String?,
        status: OcrStatus,
        scannedAtMillis: Long?
    ) {
        withContext(ioDispatcher) {
            database.withTransaction {
                screenshotDao.updateOcrResult(
                    id = id,
                    ocrText = ocrText,
                    ocrLanguage = ocrLanguage,
                    ocrStatus = status.name,
                    scannedAtMillis = scannedAtMillis
                )
                val entity = screenshotDao.getById(id)
                if (entity != null) {
                    ftsDao.upsert(ftsRowFor(entity))
                }
            }
        }
    }

    /**
     * Builds the FTS row for [entity]: recognized text plus the
     * screenshot's current tag names and folder name, so search
     * matches text, tags, and folders. Must be called inside a
     * transaction (reads are part of the same unit of work).
     */
    override suspend fun setOcrStatus(id: Long, status: OcrStatus, attempts: Int) {
        withContext(ioDispatcher) {
            screenshotDao.updateOcrStatus(id, status.name, attempts)
        }
    }

    override suspend fun saveOcrResult(
        id: Long,
        result: OcrResult,
        attempts: Int,
        scannedAtMillis: Long?
    ) {
        withContext(ioDispatcher) {
            database.withTransaction {
                screenshotDao.updateOcrResultWithAttempts(
                    id = id,
                    ocrText = result.text,
                    ocrLanguage = result.language,
                    ocrStatus = OcrStatus.DONE.name,
                    scannedAtMillis = scannedAtMillis,
                    attempts = attempts
                )
                val entity = screenshotDao.getById(id)
                if (entity != null) {
                    ftsDao.upsert(ftsRowFor(entity))
                }
                ocrLineDao.deleteForScreenshot(id)
                if (result.lines.isNotEmpty()) {
                    ocrLineDao.insertAll(
                        result.lines.map { line ->
                            line.copy(screenshotId = id, id = 0L).toEntity()
                        }
                    )
                }
            }
        }
    }

    override suspend fun applyClassification(
        id: Long,
        category: ScreenshotCategory?,
        folderId: Long?,
        confidence: Float,
        needsReview: Boolean
    ) {
        withContext(ioDispatcher) {
            database.withTransaction {
                screenshotDao.updateClassification(
                    id = id,
                    category = category?.name,
                    folderId = folderId,
                    confidence = confidence,
                    needsReview = needsReview,
                    userCorrected = false
                )
                screenshotDao.getById(id)?.let { entity -> ftsDao.upsert(ftsRowFor(entity)) }
            }
        }
    }

    override suspend fun applyUserCorrection(
        id: Long,
        category: ScreenshotCategory?,
        folderId: Long?
    ) {
        val resolvedFolderId = folderId ?: category?.let {
            BuiltInFolders.folderIdForCategory(it)
        }
        withContext(ioDispatcher) {
            database.withTransaction {
                screenshotDao.updateClassification(
                    id = id,
                    category = category?.name,
                    folderId = resolvedFolderId,
                    confidence = 1f,
                    needsReview = false,
                    userCorrected = true
                )
                screenshotDao.getById(id)?.let { entity -> ftsDao.upsert(ftsRowFor(entity)) }
            }
        }
    }

    override fun observeOcrLines(screenshotId: Long): Flow<List<OcrLine>> =
        ocrLineDao.observeForScreenshot(screenshotId)
            .map { list -> list.map { it.toDomain() } }
            .flowOn(defaultDispatcher)

    override suspend fun ocrLinesFor(screenshotId: Long): List<OcrLine> =
        withContext(ioDispatcher) {
            ocrLineDao.getForScreenshot(screenshotId).map { it.toDomain() }
        }

    private suspend fun ftsRowFor(entity: ScreenshotEntity): ScreenshotFts {
        val tagNames = tagDao.getTagsForScreenshot(entity.id)
            .joinToString(separator = " ") { it.name }
        val folderName = entity.folderId?.let { folderDao.getById(it)?.name } ?: ""
        return ScreenshotFts(
            rowid = entity.id,
            ocrText = entity.ocrText,
            tagsText = tagNames,
            folderName = folderName
        )
    }

    private companion object {
        const val PAGE_SIZE = 40
    }
}
