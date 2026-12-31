package com.snapsort.app.core.data.work

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.provider.MediaStore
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
 * one-time work item ([SCAN_WORK_NAME]): while a scan is running a
 * new trigger APPENDS one follow-up run (so a screenshot taken
 * mid-scan still gets indexed by exactly one more pass), and while
 * idle triggers coalesce into a single pending run. A periodic
 * catch-up job (30 min, battery-optimization may delay it) plus a
 * MediaStore content-trigger job (see [scheduleContentTriggerJob])
 * cover the cases the in-process observer misses while dead.
 *
 * No foreground service is used — progress is posted through
 * ordinary notifications, per the phase constraints.
 */
class ScanScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {

    /**
     * Enqueue an immediate scan. Safe to call often: if a scan is
     * already pending/running, at most one follow-up run is queued.
     */
    fun enqueueScan() {
        val request = OneTimeWorkRequestBuilder<ScanWorker>()
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            SCAN_WORK_NAME,
            ExistingWorkPolicy.APPEND_OR_REPLACE,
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

    /**
     * Arms the one-shot MediaStore content-trigger job: the system
     * fires [MediaScanJobService] when the images provider changes,
     * even with the app process dead (where the in-process
     * ContentObserver cannot run). Scheduling the same job id
     * replaces any pending trigger, so calling this often (app
     * start, after each firing) is safe. Content-trigger jobs
     * cannot be persisted (JobInfo rejects the combination), so
     * the trigger is re-armed on boot by BootReceiver via
     * RECEIVE_BOOT_COMPLETED, and on every app start.
     */
    fun scheduleContentTriggerJob() {
        val jobScheduler =
            context.getSystemService(JobScheduler::class.java) ?: return
        val info = JobInfo.Builder(
            CONTENT_TRIGGER_JOB_ID,
            ComponentName(context, MediaScanJobService::class.java)
        )
            .addTriggerContentUri(
                JobInfo.TriggerContentUri(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS
                )
            )
            .build()
        runCatching { jobScheduler.schedule(info) }
    }

    companion object {
        const val SCAN_WORK_NAME = "screenshot_scan"
        const val PERIODIC_SCAN_WORK_NAME = "screenshot_scan_periodic"
        const val NOTIFICATION_CHANNEL_ID = "scan_progress"
        const val PROGRESS_NOTIFICATION_ID = 1001
        const val CONTENT_TRIGGER_JOB_ID = 2001
    }
}
