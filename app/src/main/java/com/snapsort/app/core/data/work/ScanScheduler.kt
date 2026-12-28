package com.snapsort.app.core.data.work

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/**
 * Enqueues gallery scans. All triggers funnel into one unique
 * one-time work item ([SCAN_WORK_NAME]) with KEEP policy, so app
 * open, the content observer, manual taps, and retries coalesce
 * into a single run instead of piling up. A periodic catch-up job
 * (30 min, battery-optimization may delay it) covers the cases the
 * observer misses while the process is dead.
 *
 * No foreground service is used — progress is posted through
 * ordinary notifications, per the phase constraints.
 */
class ScanScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {

    /** Enqueue an immediate (coalesced) scan. Safe to call often. */
    fun enqueueScan() {
        val request = OneTimeWorkRequestBuilder<ScanWorker>()
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            SCAN_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    /** Ensure the periodic catch-up scan is scheduled exactly once. */
    fun enqueuePeriodicScan() {
        val request = PeriodicWorkRequestBuilder<ScanWorker>(30, TimeUnit.MINUTES)
            .setConstraints(
                Constraints.Builder()
                    // No charging/network requirement: screenshots are
                    // local, and requiring idle/charging would delay
                    // indexing unnecessarily. Battery optimization
                    // may still defer it — that's the honest limit.
                    .build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_SCAN_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    companion object {
        const val SCAN_WORK_NAME = "screenshot_scan"
        const val PERIODIC_SCAN_WORK_NAME = "screenshot_scan_periodic"
        const val NOTIFICATION_CHANNEL_ID = "scan_progress"
        const val PROGRESS_NOTIFICATION_ID = 1001
    }
}
