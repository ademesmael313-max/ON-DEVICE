package com.snapsort.app.core.data.rules

import com.snapsort.app.core.common.IoDispatcher
import com.snapsort.app.core.data.local.BuiltInFolders
import com.snapsort.app.core.data.local.dao.ExtractedFieldDao
import com.snapsort.app.core.data.local.dao.RuleDao
import com.snapsort.app.core.data.local.dao.ScreenshotDao
import com.snapsort.app.core.data.local.entity.toDomain
import com.snapsort.app.domain.classify.RuleEngine
import com.snapsort.app.domain.classify.RuleOutcome
import com.snapsort.app.domain.model.ExtractedFieldType
import com.snapsort.app.domain.model.Rule
import com.snapsort.app.domain.model.RuleConditionType
import com.snapsort.app.domain.model.Screenshot
import com.snapsort.app.domain.model.ScreenshotCategory
import com.snapsort.app.domain.repository.ScreenshotRepository
import com.snapsort.app.domain.repository.TagRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

/** Snapshot of one screenshot taken before a rules sweep, for undo. */
data class RuleUndoEntry(
    val screenshotId: Long,
    val folderId: Long?,
    val category: String?,
    val isNeedsReview: Boolean,
    val categoryConfidence: Float,
    val isFavorite: Boolean,
    val tagIds: List<Long>
)

/** Live-preview result: total match count plus the newest matches. */
data class RulesPreview(
    val count: Int,
    val items: List<Screenshot>
)

/**
 * Applies user auto-sort rules: evaluates them for new OCR items
 * (called by the classification pipeline) and sweeps the existing
 * library on demand with one-level undo.
 *
 * Priority, enforced here and in the processor: **user
 * corrections first** (user-corrected screenshots are never even
 * loaded for writes), then user rules via [RuleEngine], then the
 * built-in classifier.
 *
 * [applyRulesToExisting] snapshots every row it changes;
 * [undoLastApply] restores folder/category, favorite flag, and
 * the exact tag set. A row the user corrected in the meantime is
 * skipped by undo so a correction is never rolled back.
 */
@Singleton
class RuleApplicationService @Inject constructor(
    private val screenshotDao: ScreenshotDao,
    private val extractedFieldDao: ExtractedFieldDao,
    private val ruleDao: RuleDao,
    private val screenshotRepository: ScreenshotRepository,
    private val tagRepository: TagRepository,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {

    private val undoSnapshot = AtomicReference<List<RuleUndoEntry>?>(null)

    /** Enabled rules in priority order, for pipeline evaluation. */
    suspend fun enabledRules(): List<Rule> = withContext(ioDispatcher) {
        ruleDao.getEnabledList().map { it.toDomain() }
    }

    /** Evaluates the enabled rule set against fresh OCR output. */
    suspend fun evaluateEnabled(ocrText: String, amounts: List<Double>): RuleOutcome =
        RuleEngine.evaluate(enabledRules(), ocrText, amounts)

    /**
     * Live builder preview: how many existing screenshots a draft
     * rule matches, plus the newest few. Mirrors apply semantics
     * (DONE, never user-corrected) so the preview cannot promise
     * what application would not do.
     */
    suspend fun preview(
        conditionType: RuleConditionType,
        keyword: String,
        amountThreshold: Double?,
        limit: Int = PREVIEW_LIMIT
    ): RulesPreview = withContext(ioDispatcher) {
        when (conditionType) {
            RuleConditionType.TEXT_CONTAINS -> {
                val needle = keyword.trim().escapeLike()
                if (needle.isEmpty()) {
                    RulesPreview(count = 0, items = emptyList())
                } else {
                    RulesPreview(
                        count = screenshotDao.countTextContains(needle),
                        items = screenshotDao.previewTextContains(needle, limit)
                            .map { it.toDomain() }
                    )
                }
            }
            RuleConditionType.AMOUNT_ABOVE -> {
                if (amountThreshold == null) {
                    RulesPreview(count = 0, items = emptyList())
                } else {
                    RulesPreview(
                        count = screenshotDao.countAmountAbove(amountThreshold),
                        items = screenshotDao.previewAmountAbove(amountThreshold, limit)
                            .map { it.toDomain() }
                    )
                }
            }
        }
    }

    /** Attaches a tag by name, creating the tag when missing. */
    suspend fun attachTagByName(screenshotId: Long, tagName: String) {
        val name = tagName.trim()
        if (name.isEmpty()) return
        val tagId = resolveTagId(name)
        tagRepository.attachTag(screenshotId, tagId)
    }

    /**
     * Sweeps every DONE, never-user-corrected screenshot through
     * the full ordered rule set and applies matching outcomes.
     * Returns how many screenshots actually changed; the prior
     * state of those rows is kept for [undoLastApply]. Re-running
     * with no rule edits changes nothing (and yields 0).
     */
    suspend fun applyRulesToExisting(): Int = withContext(ioDispatcher) {
        val rules = ruleDao.getEnabledList().map { it.toDomain() }
        if (rules.isEmpty()) return@withContext 0

        val entries = mutableListOf<RuleUndoEntry>()
        var changed = 0
        var offset = 0
        while (true) {
            val batch = screenshotDao.getDoneForRules(BATCH_SIZE, offset)
            if (batch.isEmpty()) break
            for (entity in batch) {
                val screenshot = entity.toDomain()
                // SQL already excludes corrections; re-check before
                // any write so the invariant holds even if the
                // query changes later.
                if (screenshot.isUserCorrected) continue

                val amounts = extractedFieldDao.getForScreenshot(entity.id)
                    .filter { it.type == ExtractedFieldType.AMOUNT.name }
                    .mapNotNull { RuleEngine.parseAmount(it.value) }
                val outcome = RuleEngine.evaluate(rules, screenshot.ocrText, amounts)
                if (outcome.isEmpty) continue

                val currentTags = tagRepository.tagsForScreenshot(entity.id)
                if (!changesAnything(screenshot, currentTags.map { it.name }, outcome)) {
                    continue
                }
                entries += RuleUndoEntry(
                    screenshotId = screenshot.id,
                    folderId = screenshot.folderId,
                    category = screenshot.category,
                    isNeedsReview = screenshot.isNeedsReview,
                    categoryConfidence = screenshot.categoryConfidence,
                    isFavorite = screenshot.isFavorite,
                    tagIds = currentTags.map { it.id }
                )
                applyOutcomeWrites(screenshot.id, outcome)
                changed++
            }
            offset += batch.size
            if (batch.size < BATCH_SIZE) break
        }

        if (entries.isNotEmpty()) {
            undoSnapshot.set(entries)
        }
        changed
    }

    fun canUndo(): Boolean = undoSnapshot.get() != null

    /**
     * Restores the most recent [applyRulesToExisting] sweep.
     * Rows corrected by the user after the sweep are left alone.
     * Returns true when a snapshot existed (and was consumed).
     */
    suspend fun undoLastApply(): Boolean {
        val entries = undoSnapshot.getAndSet(null) ?: return false
        withContext(ioDispatcher) {
            for (entry in entries) {
                val current = screenshotRepository.getById(entry.screenshotId) ?: continue
                if (current.isUserCorrected) continue

                screenshotRepository.applyClassification(
                    id = entry.screenshotId,
                    category = ScreenshotCategory.fromStored(entry.category),
                    folderId = entry.folderId,
                    confidence = entry.categoryConfidence,
                    needsReview = entry.isNeedsReview
                )
                screenshotRepository.setFavorite(entry.screenshotId, entry.isFavorite)

                val currentTagIds = tagRepository
                    .tagsForScreenshot(entry.screenshotId)
                    .map { it.id }
                    .toSet()
                currentTagIds
                    .filter { it !in entry.tagIds }
                    .forEach { tagRepository.detachTag(entry.screenshotId, it) }
                entry.tagIds
                    .filter { it !in currentTagIds }
                    .forEach { tagRepository.attachTag(entry.screenshotId, it) }
            }
        }
        return true
    }

    /** Writes one outcome: folder first (so tag FTS refresh sees it), then tags, then favorite. */
    private suspend fun applyOutcomeWrites(screenshotId: Long, outcome: RuleOutcome) {
        if (outcome.hasFolderOutcome) {
            val resolvedFolderId = outcome.folderId
                ?: outcome.category?.let { BuiltInFolders.folderIdForCategory(it) }
            screenshotRepository.applyClassification(
                id = screenshotId,
                category = outcome.category,
                folderId = resolvedFolderId,
                confidence = RULE_CONFIDENCE,
                needsReview = false
            )
        }
        outcome.tagNames.forEach { attachTagByName(screenshotId, it) }
        if (outcome.favorite) {
            screenshotRepository.setFavorite(screenshotId, true)
        }
    }

    private fun changesAnything(
        screenshot: Screenshot,
        currentTagNames: List<String>,
        outcome: RuleOutcome
    ): Boolean {
        if (outcome.hasFolderOutcome) {
            val resolvedFolderId = outcome.folderId
                ?: outcome.category?.let { BuiltInFolders.folderIdForCategory(it) }
            if (resolvedFolderId != screenshot.folderId ||
                outcome.category?.name != screenshot.category
            ) {
                return true
            }
        }
        if (outcome.favorite && !screenshot.isFavorite) return true
        val missingTag = outcome.tagNames.any { name ->
            currentTagNames.none { it.equals(name, ignoreCase = true) }
        }
        return missingTag
    }

    private suspend fun resolveTagId(name: String): Long {
        val existing = tagRepository.observeAll().first()
            .firstOrNull { it.name.equals(name, ignoreCase = true) }
        return existing?.id ?: tagRepository.create(name, DEFAULT_TAG_COLOR_ARGB)
    }

    private fun String.escapeLike(): String =
        replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

    companion object {
        private const val BATCH_SIZE = 200
        private const val PREVIEW_LIMIT = 12

        /** Rule filings are deterministic (user-authored), hence full confidence. */
        private const val RULE_CONFIDENCE = 1f

        /** Color for tags first created by a rule (matches the Receipts accent). */
        private const val DEFAULT_TAG_COLOR_ARGB = 0xFF6D28D9.toInt()
    }
}
