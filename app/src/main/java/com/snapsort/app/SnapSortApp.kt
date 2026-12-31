package com.snapsort.app

import android.app.Application
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.snapsort.app.core.data.repository.FolderRepositoryImpl
import com.snapsort.app.core.data.work.ClassificationScheduler
import com.snapsort.app.core.data.work.OcrScheduler
import com.snapsort.app.core.data.work.ScanScheduler
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Application entry point. Hilt owns the dependency graph; OCR and
 * indexing never run here.
 *
 * Gallery scanning triggers registered at process start:
 * - a periodic WorkManager catch-up scan (battery optimization may
 *   delay it — Android platform limit, no foreground service);
 * - a MediaStore [ContentObserver] (debounced) so a screenshot taken
 *   while the process is alive enqueues a scan without any manual
 *   rescan. Observers cannot outlive the process, which is exactly
 *   why the periodic job and the app-open check also exist.
 * Built-in folders are seeded on a background dispatcher.
 */
@HiltAndroidApp
class SnapSortApp : Application(), Configuration.Provider {

    @Inject
    lateinit var folderRepository: FolderRepositoryImpl

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var scanScheduler: ScanScheduler

    @Inject
    lateinit var ocrScheduler: OcrScheduler

    @Inject
    lateinit var classificationScheduler: ClassificationScheduler

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val observerHandler = Handler(Looper.getMainLooper())

    private val pendingScanRun = Runnable { scanScheduler.enqueueScan() }

    private val mediaObserver = object : ContentObserver(observerHandler) {
        override fun onChange(selfChange: Boolean) {
            // Debounce bursty MediaStore change notifications.
            observerHandler.removeCallbacks(pendingScanRun)
            observerHandler.postDelayed(pendingScanRun, OBSERVER_DEBOUNCE_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        appScope.launch { folderRepository.ensureBuiltIns() }
        scanScheduler.enqueuePeriodicScan()
        scanScheduler.scheduleContentTriggerJob()
        ocrScheduler.enqueuePeriodicOcr()
        classificationScheduler.enqueuePeriodicClassification()
        // Registered unconditionally: observing needs no permission,
        // deliveries only occur for permitted media, and the scan
        // worker re-checks access before reading. Registering only
        // when permission was already granted at process start meant
        // a mid-session grant (e.g. from the Home banner) got no
        // observer — and no scan — until the next process restart.
        registerMediaObserver()
    }

    private fun registerMediaObserver() {
        runCatching {
            contentResolver.registerContentObserver(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                true,
                mediaObserver
            )
        }
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    companion object {
        private const val OBSERVER_DEBOUNCE_MS = 2_000L
    }
}
