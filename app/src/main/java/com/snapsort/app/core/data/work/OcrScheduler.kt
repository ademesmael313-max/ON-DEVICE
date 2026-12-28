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
 * Enqueues OCR backlog drains. Unique-work KEEP coalesces every
 * trigger (scan finished, app open, observer) into one run.
 * The request requires battery-not-low at the platform level; the
 * queue additionally re-checks battery/storage between batches.
 */
class OcrScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {

    fun enqueueOcr() {
        val request = OneTimeWorkRequestBuilder<OcrWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiresBatteryNotLow(true)
                    .build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            OCR_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    fun enqueuePeriodicOcr() {
        val request = PeriodicWorkRequestBuilder<OcrWorker>(30, TimeUnit.MINUTES)
            .setConstraints(
                Constraints.Builder()
                    .setRequiresBatteryNotLow(true)
                    .build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_OCR_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    companion object {
        const val OCR_WORK_NAME = "ocr_processing"
        const val PERIODIC_OCR_WORK_NAME = "ocr_processing_periodic"
    }
}
