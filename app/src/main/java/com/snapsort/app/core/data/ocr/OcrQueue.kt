package com.snapsort.app.core.data.ocr

import com.snapsort.app.core.common.IoDispatcher
import com.snapsort.app.core.data.classify.ClassificationProcessor
import com.snapsort.app.core.data.local.dao.ScreenshotDao
import com.snapsort.app.core.data.local.entity.toDomain
import com.snapsort.app.core.data.preferences.UserPreferencesRepository
import com.snapsort.app.domain.model.OcrStatus
import com.snapsort.app.domain.model.Screenshot
import com.snapsort.app.domain.repository.ScreenshotRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Outcome of one backlog drain. */
data class OcrQueueResult(
    val processed: Int = 0,
    val succeeded: Int = 0,
    val failed: Int = 0,
    val pauseReason: PauseReason? = null
) {
    val isPaused: Boolean get() = pauseReason != null
}

/**
 * The OCR backlog queue.
 *
 * - **Newest first**: batches are taken by `dateTakenMillis DESC`,
 *   so the screenshots a user just took become searchable first.
 * - **Limited concurrency**: a semaphore caps simultaneous
 *   recognitions (the ML Kit client and bitmap tiles are heavy);
 *   one image at a time per permit keeps peak memory bounded.
 * - **Retry with backoff**: each item gets up to [MAX_ATTEMPTS]
 *   tries with exponential delay; attempts are persisted, so a
 *   killed process resumes the count instead of restarting it.
 * - **Permanent failures**: items that exhaust attempts are marked
 *   [OcrStatus.FAILED] and leave the eligible set (the pending
 *   query requires `ocrAttempts < MAX_ATTEMPTS`).
 * - **Paused, not failed**: low battery/storage stops the drain
 *   cleanly between batches; the next trigger resumes.
 *
 * Stale `PROCESSING` rows from a killed run are reset to `PENDING`
 * at drain start. Rows already exhausted to `FAILED` by an older
 * build are recovered exactly once (status/attempts reset, flag
 * persisted) so a pipeline fix gets to retry them (see
 * [recoverFailedOnce]).
 */
class OcrQueue @Inject constructor(
    private val screenshotDao: ScreenshotDao,
    private val screenshotRepository: ScreenshotRepository,
    private val processor: OcrProcessor,
    private val constraints: ProcessingConstraints,
    private val classificationProcessor: ClassificationProcessor,
    private val userPreferencesRepository: UserPreferencesRepository,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {

    suspend fun processBacklog(): OcrQueueResult = withContext(ioDispatcher) {
        screenshotDao.resetProcessingToPending()
        recoverFailedOnce()

        var processed = 0
        var succeeded = 0
        var failed = 0
        val semaphore = Semaphore(MAX_CONCURRENCY)

        while (true) {
            constraints.currentPauseReason()?.let { reason ->
                return@withContext OcrQueueResult(
                    processed = processed,
                    succeeded = succeeded,
                    failed = failed,
                    pauseReason = reason
                )
            }

            val batch = screenshotDao.getPendingOcr(
                statuses = listOf(OcrStatus.PENDING.name, OcrStatus.FAILED.name),
                maxAttempts = MAX_ATTEMPTS,
                limit = BATCH_SIZE
            )
            if (batch.isEmpty()) break

            val results = coroutineScope {
                batch.map { entity ->
                    async {
                        semaphore.withPermit {
                            processWithRetry(entity.toDomain())
                        }
                    }
                }.awaitAll()
            }
            processed += results.size
            succeeded += results.count { it }
            failed += results.size - results.count { it }
            // Loop back for the next newest batch (or the pause check).
        }

        OcrQueueResult(
            processed = processed,
            succeeded = succeeded,
            failed = failed
        )
    }

    /**
     * One-time recovery: rows an older build exhausted to FAILED
     * (e.g. every image failing the bounds-probe bug) go back to
     * PENDING with attempts reset, exactly once. The flag is set
     * after the reset; if the process dies in between, the next
     * drain simply resets again (idempotent) — the reset itself
     * is one UPDATE, so there is no half-recovered state.
     */
    private suspend fun recoverFailedOnce() {
        if (userPreferencesRepository.ocrFailedRecoveryDone.first()) return
        screenshotDao.resetFailedToPending()
        userPreferencesRepository.setOcrFailedRecoveryDone(true)
    }

    /** Returns true on success. Cancellation always propagates. */
    private suspend fun processWithRetry(screenshot: Screenshot): Boolean {
        var attempts = screenshot.ocrAttempts
        var claimed = false
        while (attempts < MAX_ATTEMPTS) {
            attempts++
            if (!claimed) {
                // Atomic claim: only the worker that flips the row
                // PENDING/FAILED -> PROCESSING processes it. A
                // concurrent one-time/periodic worker sees 0 rows
                // affected and skips the row instead of duplicating
                // OCR, extracted-field, and classification writes.
                if (screenshotDao.claimForOcr(screenshot.id, attempts) == 0) {
                    return false
                }
                claimed = true
            } else {
                // Retry after a transient failure: this caller
                // already owns the row (still PROCESSING).
                screenshotRepository.setOcrStatus(
                    id = screenshot.id,
                    status = OcrStatus.PROCESSING,
                    attempts = attempts
                )
            }
            try {
                val result = processor.process(screenshot)
                screenshotRepository.saveOcrResult(
                    id = screenshot.id,
                    result = result,
                    attempts = attempts,
                    scannedAtMillis = System.currentTimeMillis()
                )
                // File it (or park it in Needs review) right away.
                // A classification hiccup must not fail the OCR
                // item: the backfill worker retries unclassified
                // rows, while re-OCR would waste battery.
                try {
                    classificationProcessor.classifyAndPersist(
                        screenshot = screenshot,
                        ocrText = result.text
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Left unclassified for the backfill worker.
                }
                return true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (attempts >= MAX_ATTEMPTS) {
                    screenshotRepository.setOcrStatus(
                        id = screenshot.id,
                        status = OcrStatus.FAILED,
                        attempts = attempts
                    )
                    return false
                }
                delay(backoffMillis(attempts))
            }
        }
        return false
    }

    companion object {
        const val MAX_ATTEMPTS = 3
        const val MAX_CONCURRENCY = 2
        const val BATCH_SIZE = 50

        /** Exponential backoff: 1s, 2s, 4s… capped at 8s. */
        fun backoffMillis(attempt: Int): Long {
            val shift = (attempt - 1).coerceIn(0, 3)
            return (1000L shl shift).coerceAtMost(8_000L)
        }
    }
}
