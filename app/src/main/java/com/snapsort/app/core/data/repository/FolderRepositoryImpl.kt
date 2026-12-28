package com.snapsort.app.core.data.repository

import com.snapsort.app.core.common.DefaultDispatcher
import com.snapsort.app.core.common.IoDispatcher
import com.snapsort.app.core.data.local.BuiltInFolders
import com.snapsort.app.core.data.local.dao.FolderDao
import com.snapsort.app.core.data.local.entity.FolderEntity
import com.snapsort.app.domain.model.Folder
import com.snapsort.app.domain.repository.FolderRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Room-backed [FolderRepository]. Built-in folders are seeded lazily
 * on first read so seeding always runs on a background dispatcher.
 */
class FolderRepositoryImpl(
    private val folderDao: FolderDao,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher
) : FolderRepository {

    private val seedMutex = Mutex()

    override fun observeAll(): Flow<List<Folder>> =
        folderDao.observeAllWithCounts()
            .map { rows ->
                rows.map { row ->
                    Folder(
                        id = row.id,
                        name = row.name,
                        iconName = row.iconName,
                        colorArgb = row.colorArgb,
                        isBuiltIn = row.isBuiltIn,
                        sortOrder = row.sortOrder,
                        screenshotCount = row.screenshotCount
                    )
                }
            }
            .flowOn(defaultDispatcher)

    override suspend fun getById(id: Long): Folder? =
        withContext(ioDispatcher) {
            ensureBuiltInsLocked()
            folderDao.getById(id)?.let { entity ->
                Folder(
                    id = entity.id,
                    name = entity.name,
                    iconName = entity.iconName,
                    colorArgb = entity.colorArgb,
                    isBuiltIn = entity.isBuiltIn,
                    sortOrder = entity.sortOrder
                )
            }
        }

    override suspend fun upsert(folder: Folder): Long =
        withContext(ioDispatcher) {
            folderDao.insert(
                FolderEntity(
                    id = folder.id,
                    name = folder.name,
                    iconName = folder.iconName,
                    colorArgb = folder.colorArgb,
                    isBuiltIn = folder.isBuiltIn,
                    sortOrder = folder.sortOrder,
                    createdAtMillis = System.currentTimeMillis()
                )
            )
        }

    override suspend fun delete(id: Long) {
        withContext(ioDispatcher) { folderDao.deleteById(id) }
    }

    /**
     * Inserts built-in folders if missing. Safe to call repeatedly;
     * REPLACE on fixed ids makes it idempotent.
     */
    suspend fun ensureBuiltIns() {
        withContext(ioDispatcher) { ensureBuiltInsLocked() }
    }

    private suspend fun ensureBuiltInsLocked() {
        seedMutex.withLock {
            // REPLACE on fixed ids: idempotent on fresh installs and
            // picks up folders added in later phases on existing ones
            // (user folders are untouched — different ids).
            val now = System.currentTimeMillis()
            BuiltInFolders.defaults(now).forEach { folderDao.insert(it) }
        }
    }
}
