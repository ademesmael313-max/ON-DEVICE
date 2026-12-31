package com.snapsort.app.core.data.classify

import com.snapsort.app.core.common.IoDispatcher
import com.snapsort.app.core.data.local.BuiltInFolders
import com.snapsort.app.core.data.local.dao.ExtractedFieldDao
import com.snapsort.app.core.data.local.dao.FolderDao
import com.snapsort.app.core.data.local.dao.ScreenshotDao
import com.snapsort.app.core.data.rules.RuleApplicationService
import com.snapsort.app.core.data.local.entity.toDomain
import com.snapsort.app.core.data.local.entity.toEntity
import com.snapsort.app.domain.classify.FieldExtractor
import com.snapsort.app.domain.classify.RuleEngine
import com.snapsort.app.domain.classify.RuleOutcome
import com.snapsort.app.domain.classify.ScreenshotClassifier
import com.snapsort.app.domain.model.ExtractedFieldType
import com.snapsort.app.domain.model.Screenshot
import com.snapsort.app.domain.repository.BillingRepository
import com.snapsort.app.domain.repository.ScreenshotRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

/**
 * Process-wide classification lock. [ClassificationProcessor] is
 * not a singleton, so the lock cannot live on an instance: the
 * OCR queue's inline classify and the classification worker's
 * backfill must never write the same row (verdict + extracted
 * fields) at the same time, whichever instance handles it.
 */
private val classificationMutex = Mutex()

/**
 * Files one screenshot into its virtual folder and refreshes its
 * extracted fields.
 *
 * Invariants:
 * - **User corrections always win.** Rows flagged user-corrected
 *   are skipped entirely — automatic classification never
 *   overwrites them, and rescans don't touch existing rows at
 *   all (the gallery scanner only inserts new media ids).
 * - **User rules next (Pro).** Enabled auto-sort rules evaluate
 *   before the built-in classifier (first folder rule wins; tag
 *   and favorite actions from every match apply), but only
 *   while SnapSort Pro is active — when Pro lapses the rules
 *   pause (their data is kept) and the classifier files alone.
 *   The classifier only files screenshots no folder rule claimed.
 * - **Low confidence -> Needs review.** The classifier's null
 *   verdict files the screenshot in the virtual Needs review
 *   folder with `isNeedsReview = 1`, never a guessed category.
 * - **Folders are virtual.** Only `screenshots.folderId` changes;
 *   the original file in MediaStore is never moved or touched.
 */
class ClassificationProcessor @Inject constructor(
    private val classifier: ScreenshotClassifier,
    private val extractor: FieldExtractor,
    private val screenshotDao: ScreenshotDao,
    private val screenshotRepository: ScreenshotRepository,
    private val extractedFieldDao: ExtractedFieldDao,
    private val folderDao: FolderDao,
    private val ruleApplicationService: RuleApplicationService,
    private val billingRepository: BillingRepository,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {

    private val builtInsEnsured = AtomicBoolean(false)

    /**
     * Classifies [screenshot] from [ocrText] (defaults to the
     * screenshot's stored text) and persists verdict + extracted
     * fields. Returns false when skipped as user-corrected.
     */
    suspend fun classifyAndPersist(
        screenshot: Screenshot,
        ocrText: String = screenshot.ocrText
    ): Boolean = withContext(ioDispatcher) {
        classificationMutex.withLock {
            if (screenshot.isUserCorrected) {
                false
            } else {
                ensureBuiltIns()

                val fields = extractor.extract(ocrText)
                    .map { field -> field.copy(id = 0L, screenshotId = screenshot.id) }
                val amounts = fields
                    .filter { it.type == ExtractedFieldType.AMOUNT }
                    .mapNotNull { RuleEngine.parseAmount(it.value) }

                // User rules run before the built-in classifier; a
                // folder rule, when one fires, replaces the guess.
                val outcome = if (billingRepository.currentIsPro()) {
                    ruleApplicationService.evaluateEnabled(ocrText, amounts)
                } else {
                    RuleOutcome()
                }
                if (outcome.hasFolderOutcome) {
                    val resolvedFolderId = outcome.folderId
                        ?: outcome.category?.let { category ->
                            BuiltInFolders.folderIdForCategory(category)
                        }
                    screenshotRepository.applyClassification(
                        id = screenshot.id,
                        category = outcome.category,
                        folderId = resolvedFolderId,
                        confidence = 1f,
                        needsReview = false
                    )
                } else {
                    val result = classifier.classify(ocrText)
                    val folderId = result.category?.let { category ->
                        BuiltInFolders.folderIdForCategory(category)
                    } ?: BuiltInFolders.NEEDS_REVIEW_ID

                    screenshotRepository.applyClassification(
                        id = screenshot.id,
                        category = result.category,
                        folderId = folderId,
                        confidence = result.confidence,
                        needsReview = result.needsReview
                    )
                }

                extractedFieldDao.deleteForScreenshot(screenshot.id)
                if (fields.isNotEmpty()) {
                    extractedFieldDao.insertAll(fields.map { it.toEntity() })
                }

                // Additive outcomes apply regardless of who filed.
                outcome.tagNames.forEach { tagName ->
                    ruleApplicationService.attachTagByName(screenshot.id, tagName)
                }
                if (outcome.favorite) {
                    screenshotRepository.setFavorite(screenshot.id, true)
                }
                true
            }
        }
    }

    /**
     * One backfill batch: DONE screenshots not yet filed (and not
     * user-corrected), newest first. Returns how many were filed.
     */
    suspend fun processUnclassifiedBatch(limit: Int = DEFAULT_BATCH_SIZE): Int =
        withContext(ioDispatcher) {
            ensureBuiltIns()
            val batch = screenshotDao.getUnclassified(limit)
            var filed = 0
            for (entity in batch) {
                if (classifyAndPersist(entity.toDomain())) filed++
            }
            filed
        }

    suspend fun countUnclassified(): Int = withContext(ioDispatcher) {
        screenshotDao.countUnclassified()
    }

    private suspend fun ensureBuiltIns() {
        if (!builtInsEnsured.compareAndSet(false, true)) return
        val now = System.currentTimeMillis()
        BuiltInFolders.defaults(now).forEach { folderDao.insert(it) }
    }

    companion object {
        const val DEFAULT_BATCH_SIZE = 50
    }
}
