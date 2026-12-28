package com.snapsort.app.core.data.repository

import com.snapsort.app.core.common.IoDispatcher
import com.snapsort.app.core.data.preferences.UserPreferencesRepository
import com.snapsort.app.core.data.scanner.MediaStoreScanner
import com.snapsort.app.core.data.work.ScanScheduler
import com.snapsort.app.domain.repository.ScreenshotScannerRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * [ScreenshotScannerRepository] implementation: folder discovery
 * via [MediaStoreScanner], custom folders via DataStore-backed
 * [UserPreferencesRepository], scans via [ScanScheduler].
 */
class ScreenshotScannerRepositoryImpl(
    private val scanner: MediaStoreScanner,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val scheduler: ScanScheduler,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : ScreenshotScannerRepository {

    override fun observeCustomFolders(): Flow<Set<String>> =
        userPreferencesRepository.customScreenshotFolders

    override suspend fun discoverFolders(): List<String> =
        withContext(ioDispatcher) { scanner.discoverScreenshotFolders() }

    override suspend fun addCustomFolder(path: String) {
        userPreferencesRepository.addCustomScreenshotFolder(path)
    }

    override suspend fun removeCustomFolder(path: String) {
        userPreferencesRepository.removeCustomScreenshotFolder(path)
    }

    override fun scanNow() {
        scheduler.enqueueScan()
    }
}
