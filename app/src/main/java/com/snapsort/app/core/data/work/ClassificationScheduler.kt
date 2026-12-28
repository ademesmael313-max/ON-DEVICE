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
 * Enqueues classification backfill drains. Normal flow classifies
 * inline right after OCR; this worker catches anything missed
 * (e.g. rows OCR'd before the classifier existed, or an inline
 * classification that failed transiently).
 */
class ClassificationScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {

    fun enqueueClassification() {
        val request = OneTimeWorkRequestBuilder<ClassificationWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiresBatteryNotLow(true)
                    .build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            CLASSIFICATION_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    fun enqueuePeriodicClassification() {
        val request = PeriodicWorkRequestBuilder<ClassificationWorker>(30, TimeUnit.MINUTES)
            .setConstraints(
                Constraints.Builder()
                    .setRequiresBatteryNotLow(true)
                    .build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_CLASSIFICATION_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    companion object {
        const val CLASSIFICATION_WORK_NAME = "classification"
        const val PERIODIC_CLASSIFICATION_WORK_NAME = "classification_periodic"
    }
}
