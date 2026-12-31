package com.snapsort.app.core.data.work

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.snapsort.app.R
import com.snapsort.app.core.common.IoDispatcher
import com.snapsort.app.core.common.MediaAccessState
import com.snapsort.app.core.common.MediaPermission
import com.snapsort.app.core.data.local.dao.RemovedMediaDao
import com.snapsort.app.core.data.local.dao.ScreenshotDao
import com.snapsort.app.core.data.preferences.UserPreferencesRepository
import com.snapsort.app.core.data.scanner.MediaStoreScanner
import com.snapsort.app.domain.model.OcrStatus
import com.snapsort.app.domain.model.ScanProgress
import com.snapsort.app.domain.model.ScanState
import com.snapsort.app.domain.model.Screenshot
import com.snapsort.app.domain.repository.ScanProgressRepository
import com.snapsort.app.domain.repository.ScreenshotRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Background gallery scan (one-time and periodic share this worker).
 *
 * Resumability: images stream from MediaStore in batches; each
 * batch is committed (and progress persisted) before the next is
 * read. Media ids already indexed are skipped, so killing the app
 * mid-scan loses nothing — the next run (WorkManager retry, app
 * open, content trigger, or the periodic job) continues where the
 * index left off. Original files are only ever read.
 *
 * Deleted-file cleanup runs only under FULL access: with partial
 * ("selected photos") access, MediaStore hides unselected photos,
 * and their index entries must not be deleted for being invisible.
 *
 * Battery optimization may delay this work (especially periodic);
 * that is an Android platform limit, documented rather than fought
 * with a foreground service.
 */
@HiltWorker
class ScanWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val scanner: MediaStoreScanner,
    private val screenshotDao: ScreenshotDao,
    private val screenshotRepository: ScreenshotRepository,
    private val scanProgressRepository: ScanProgressRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val ocrScheduler: OcrScheduler,
    private val removedMediaDao: RemovedMediaDao,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        // One scan at a time, whatever triggered it: WorkManager
        // runs the one-time and periodic chains concurrently, and
        // two scans interleaving here could double-insert and let
        // one's cleanup delete rows the other just added. When the
        // lock is held, retry shortly; the queued follow-up run
        // (APPEND_OR_REPLACE) still scans afterwards.
        if (!ScanLocks.tryAcquireScanLock()) {
            return Result.retry()
        }
        return try {
            withContext(ioDispatcher) { runScan() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Never leave persisted progress stuck at SCANNING or fail
            // silently: surface FAILED so Home shows the scan card's
            // retry action. (No exception text is persisted or logged.)
            runCatching {
                scanProgressRepository.setProgress(
                    ScanProgress(
                        state = ScanState.FAILED,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                )
            }
            Result.failure()
        } finally {
            ScanLocks.releaseScanLock()
        }
    }

    private suspend fun runScan(): Result {
        val access = MediaPermission.accessState(
            context = applicationContext,
            shouldShowRationale = false,
            hasRequestedBefore = true
        )
        if (access != MediaAccessState.FULL && access != MediaAccessState.PARTIAL) {
            scanProgressRepository.setProgress(
                ScanProgress(state = ScanState.FAILED, updatedAtMillis = System.currentTimeMillis())
            )
            return Result.failure()
        }

        val detected = scanner.discoverScreenshotFolders()
        val custom = userPreferencesRepository.customScreenshotFolders.first()
        val folders = (detected + custom).toSet()

        val existingByMediaId: Map<Long, Long> =
            screenshotDao.getIdMediaIdMappings().associate { it.mediaStoreId to it.id }
        val existingIds = existingByMediaId.keys.toMutableSet()
        // Ids the user removed from SnapSort: skipped on every
        // rescan (cleared only by "Delete all app data"). They stay
        // in seenMediaStoreIds so FULL-access cleanup is unaffected.
        val removedIds: Set<Long> = removedMediaDao.getAllIds().toSet()
        var processed = 0
        var total = 0

        scanProgressRepository.setProgress(
            ScanProgress(
                state = ScanState.SCANNING,
                scannedCount = 0,
                totalCount = 0,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
        showProgressNotification(scanned = 0, total = 0)

        val outcome = scanner.scanImagesInFolders(folders) { batch ->
            total = maxOf(total, processed + batch.size)
            for (image in batch) {
                if (image.mediaStoreId !in existingIds &&
                    image.mediaStoreId !in removedIds
                ) {
                    // IGNORE insert: a duplicate media id can never
                    // REPLACE — or orphan — an existing row.
                    screenshotRepository.insertNewFromScan(
                        Screenshot(
                            id = 0L,
                            mediaStoreId = image.mediaStoreId,
                            contentUri = image.contentUri,
                            displayName = image.displayName,
                            dateTakenMillis = image.dateTakenMillis,
                            dateAddedMillis = image.dateAddedMillis,
                            width = image.width,
                            height = image.height,
                            fileSizeBytes = image.fileSizeBytes,
                            ocrStatus = OcrStatus.PENDING,
                            ocrText = "",
                            ocrLanguage = null,
                            category = null,
                            folderId = null,
                            isFavorite = false,
                            isArchived = false,
                            scannedAtMillis = null
                        )
                    )
                    existingIds.add(image.mediaStoreId)
                }
                processed++
            }
            // Commit point: batch rows are in Room; persist progress
            // before touching the next batch.
            scanProgressRepository.setProgress(
                ScanProgress(
                    state = ScanState.SCANNING,
                    scannedCount = processed,
                    totalCount = total,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
            showProgressNotification(scanned = processed, total = total)
            true
        }

        // Cleanup: index entries whose files no longer exist.
        // Skipped under partial access (see class doc).
        if (access == MediaAccessState.FULL) {
            // Rows indexed before this scan whose files are gone.
            // (Newly inserted rows are all in seenMediaStoreIds.)
            for ((mediaStoreId, rowId) in existingByMediaId) {
                if (mediaStoreId !in outcome.seenMediaStoreIds) {
                    screenshotRepository.delete(rowId)
                }
            }
        }

        scanProgressRepository.setProgress(
            ScanProgress(
                state = ScanState.COMPLETED,
                scannedCount = processed,
                totalCount = outcome.totalCount,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
        cancelProgressNotification()
        // Newly indexed rows wait as PENDING for the OCR queue.
        ocrScheduler.enqueueOcr()
        return Result.success()
    }

    private suspend fun showProgressNotification(scanned: Int, total: Int) {
        if (!userPreferencesRepository.notificationsEnabled.first()) return
        val manager = ContextCompat.getSystemService(
            applicationContext,
            NotificationManager::class.java
        ) ?: return
        val channel = NotificationChannel(
            ScanScheduler.NOTIFICATION_CHANNEL_ID,
            applicationContext.getString(R.string.scan_notification_channel),
            NotificationManager.IMPORTANCE_LOW
        )
        manager.createNotificationChannel(channel)

        val percent = if (total > 0) (scanned * 100 / total) else 0
        val text = applicationContext.getString(
            R.string.scan_notification_progress,
            scanned,
            total,
            percent
        )
        val notification = NotificationCompat.Builder(
            applicationContext,
            ScanScheduler.NOTIFICATION_CHANNEL_ID
        )
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle(applicationContext.getString(R.string.scan_notification_title))
            .setContentText(text)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .build()
        runCatching {
            manager.notify(ScanScheduler.PROGRESS_NOTIFICATION_ID, notification)
        }
    }

    private fun cancelProgressNotification() {
        val manager = ContextCompat.getSystemService(
            applicationContext,
            NotificationManager::class.java
        ) ?: return
        manager.cancel(ScanScheduler.PROGRESS_NOTIFICATION_ID)
    }
}

/**
 * In-process guard so scan and cleanup never run twice at once,
 * regardless of how many WorkManager chains (one-time, periodic)
 * fire. Try-acquire + WorkManager retry instead of a coroutine
 * mutex: a held lock must defer, not block the worker thread.
 * Per-process, which is exactly where the duplicate-work hazard
 * exists (two workers in one process).
 */
object ScanLocks {

    @Volatile
    private var scanRunning = false

    fun tryAcquireScanLock(): Boolean {
        synchronized(this) {
            if (scanRunning) return false
            scanRunning = true
            return true
        }
    }

    fun releaseScanLock() {
        synchronized(this) { scanRunning = false }
    }
}
