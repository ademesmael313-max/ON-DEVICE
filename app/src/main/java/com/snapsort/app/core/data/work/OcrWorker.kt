package com.snapsort.app.core.data.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.snapsort.app.core.common.IoDispatcher
import com.snapsort.app.core.data.ocr.OcrQueue
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * Drains the OCR backlog once. The ML Kit engine is a DI singleton
 * (process-wide client, reused across runs). Pausing for low
 * battery/storage is a SUCCESS (work is resumable), not a failure —
 * the next trigger simply continues the queue.
 */
@HiltWorker
class OcrWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val queue: OcrQueue,
    private val classificationScheduler: ClassificationScheduler,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(ioDispatcher) {
        try {
            queue.processBacklog()
            // Catch anything the inline classification missed.
            classificationScheduler.enqueueClassification()
            Result.success()
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.retry()
        }
    }
}
