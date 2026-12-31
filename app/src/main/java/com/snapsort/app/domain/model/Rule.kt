package com.snapsort.app.domain.model

/** When a rule fires. Exactly one condition per rule. */
enum class RuleConditionType {
    /** Recognized text contains [Rule.keyword] (case-insensitive). */
    TEXT_CONTAINS,

    /** Any extracted amount is strictly above [Rule.amountThreshold]. */
    AMOUNT_ABOVE
}

/** What a firing rule does to a screenshot. */
enum class RuleActionType {
    /** File into [Rule.folderId] (or by [Rule.category] key). */
    MOVE_TO_FOLDER,

    /** Attach the tag named [Rule.tagName] (created if missing). */
    ADD_TAG,

    /** Mark as favorite. */
    SET_FAVORITE
}

/**
 * A user auto-sort rule (SnapSort Pro feature).
 *
 * Priority order is fixed: **user corrections first** (rules and
 * the built-in classifier never overwrite them), then user rules
 * in [sortOrder] order, then the built-in classifier. Folder
 * conflicts resolve to the earliest matching [MOVE_TO_FOLDER]
 * rule; tag and favorite actions from every matching rule apply.
 *
 * [keyword] is the TEXT_CONTAINS needle (unused for AMOUNT_ABOVE,
 * kept for schema compatibility). [category] stores the built-in
 * category key when [folderId] is a built-in folder, else null.
 */
data class Rule(
    val id: Long,
    val name: String,
    val keyword: String,
    val folderId: Long? = null,
    val category: String? = null,
    val isEnabled: Boolean = true,
    val sortOrder: Int = 0,
    val createdAtMillis: Long,
    val conditionType: RuleConditionType = RuleConditionType.TEXT_CONTAINS,
    val amountThreshold: Double? = null,
    val actionType: RuleActionType = RuleActionType.MOVE_TO_FOLDER,
    val tagName: String? = null
)
