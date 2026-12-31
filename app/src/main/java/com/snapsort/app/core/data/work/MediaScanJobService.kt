package com.snapsort.app.core.data.work

import android.app.job.JobParameters
import android.app.job.JobService
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Fired by the system when MediaStore's images provider changes
 * while the app process is dead — the case the in-process
 * ContentObserver in SnapSortApp cannot cover. Armed by
 * [ScanScheduler.scheduleContentTriggerJob] (re-armed on boot
 * by BootReceiver); content-trigger jobs are one-shot, so each firing
 * enqueues a scan and immediately re-arms the next trigger.
 * The scan itself still goes through WorkManager (unique work,
 * backoff, progress), never inline here.
 */
@AndroidEntryPoint
class MediaScanJobService : JobService() {

    @Inject
    lateinit var scanScheduler: ScanScheduler

    override fun onStartJob(params: JobParameters?): Boolean {
        scanScheduler.enqueueScan()
        scanScheduler.scheduleContentTriggerJob()
        jobFinished(params, false)
        return false
    }

    override fun onStopJob(params: JobParameters?): Boolean = false
}
