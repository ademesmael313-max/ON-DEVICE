package com.snapsort.app.domain.model

/**
 * A user auto-sort rule (SnapSort Pro feature; storage lands now,
 * evaluation in its own phase): when a screenshot's recognized text
 * contains [keyword], it is filed into [folderId]/[category].
 * A null [folderId] with a [category] files by category key once
 * folders are resolved.
 */
data class Rule(
    val id: Long,
    val name: String,
    val keyword: String,
    val folderId: Long?,
    val category: String?,
    val isEnabled: Boolean,
    val sortOrder: Int,
    val createdAtMillis: Long
)
