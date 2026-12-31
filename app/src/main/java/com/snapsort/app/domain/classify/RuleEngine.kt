package com.snapsort.app.domain.classify

import com.snapsort.app.domain.model.Rule
import com.snapsort.app.domain.model.RuleActionType
import com.snapsort.app.domain.model.RuleConditionType
import com.snapsort.app.domain.model.ScreenshotCategory

/**
 * The combined effect of every enabled rule matching one
 * screenshot. Folder outcome is exclusive (first matching move
 * rule wins); tags and favorite are additive across matches.
 */
data class RuleOutcome(
    val folderId: Long? = null,
    val category: ScreenshotCategory? = null,
    val tagNames: List<String> = emptyList(),
    val favorite: Boolean = false,
    val matchedRuleIds: List<Long> = emptyList()
) {
    val isEmpty: Boolean
        get() = folderId == null && category == null && tagNames.isEmpty() && !favorite

    /** True when a move rule fired (folder and/or category set). */
    val hasFolderOutcome: Boolean
        get() = folderId != null || category != null
}

/**
 * Pure, deterministic user-rule evaluation. No Android, no I/O:
 * callers pass recognized text plus the numeric amounts extracted
 * from it, and get back the combined [RuleOutcome].
 *
 * Conflict policy (priority = [Rule.sortOrder], then creation
 * time, then id):
 * - folder: the **first** matching MOVE_TO_FOLDER rule wins;
 *   later move rules are reported as matched but do not file.
 * - tags: every matching ADD_TAG rule applies (de-duplicated
 *   case-insensitively).
 * - favorite: any matching SET_FAVORITE rule applies.
 *
 * User corrections are **not** handled here: callers must skip
 * user-corrected screenshots before evaluating (corrections win).
 */
object RuleEngine {

    fun evaluate(
        rules: List<Rule>,
        ocrText: String,
        amounts: List<Double>
    ): RuleOutcome {
        val ordered = rules
            .filter { it.isEnabled }
            .sortedWith(
                compareBy<Rule> { it.sortOrder }
                    .thenBy { it.createdAtMillis }
                    .thenBy { it.id }
            )

        var folderId: Long? = null
        var category: ScreenshotCategory? = null
        val tagNames = linkedMapOf<String, String>()
        var favorite = false
        val matchedRuleIds = mutableListOf<Long>()

        for (rule in ordered) {
            if (!matches(rule, ocrText, amounts)) continue
            matchedRuleIds += rule.id
            when (rule.actionType) {
                RuleActionType.MOVE_TO_FOLDER -> {
                    if (folderId == null && category == null) {
                        folderId = rule.folderId
                        category = ScreenshotCategory.fromStored(rule.category)
                    }
                }
                RuleActionType.ADD_TAG -> {
                    val name = rule.tagName?.trim().orEmpty()
                    if (name.isNotEmpty()) {
                        tagNames.putIfAbsent(name.lowercase(), name)
                    }
                }
                RuleActionType.SET_FAVORITE -> favorite = true
            }
        }

        return RuleOutcome(
            folderId = folderId,
            category = category,
            tagNames = tagNames.values.toList(),
            favorite = favorite,
            matchedRuleIds = matchedRuleIds
        )
    }

    fun matches(rule: Rule, ocrText: String, amounts: List<Double>): Boolean =
        when (rule.conditionType) {
            RuleConditionType.TEXT_CONTAINS -> {
                val needle = rule.keyword.trim()
                needle.isNotEmpty() && ocrText.contains(needle, ignoreCase = true)
            }
            RuleConditionType.AMOUNT_ABOVE -> {
                val threshold = rule.amountThreshold ?: return false
                amounts.any { it > threshold }
            }
        }

    /**
     * Parses an extracted amount value ("5000 ETB", "4250.50",
     * "12,500") into its numeric amount, or null when the leading
     * token is not a number.
     */
    fun parseAmount(value: String): Double? =
        value.trim().substringBefore(' ').replace(",", "").toDoubleOrNull()
}
