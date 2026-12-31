package com.snapsort.app.core.data.work

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Re-arms the MediaStore content-trigger job after reboot.
 * Content-trigger jobs cannot be persisted (JobInfo rejects
 * addTriggerContentUri + persisted), so BOOT_COMPLETED is the
 * mechanism that keeps the trigger armed while the app is dead.
 */
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    @Inject
    lateinit var scanScheduler: ScanScheduler

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            scanScheduler.scheduleContentTriggerJob()
        }
    }
}
