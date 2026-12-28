package com.snapsort.app.core.data.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.snapsort.app.core.common.IoDispatcher
import com.snapsort.app.core.data.classify.ClassificationProcessor
import com.snapsort.app.core.data.ocr.ProcessingConstraints
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * Drains unclassified DONE screenshots in batches. Pauses
 * cleanly (success, resumable) when the device gate trips —
 * same low-battery/low-storage policy as OCR.
 */
@HiltWorker
class ClassificationWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val processor: ClassificationProcessor,
    private val constraints: ProcessingConstraints,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(ioDispatcher) {
        try {
            while (true) {
                if (constraints.currentPauseReason() != null) {
                    return@withContext Result.success()
                }
                val filed = processor.processUnclassifiedBatch()
                if (filed == 0) break
            }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
