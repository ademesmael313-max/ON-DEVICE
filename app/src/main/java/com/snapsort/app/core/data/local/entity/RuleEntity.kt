package com.snapsort.app.core.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.snapsort.app.domain.model.Rule

/**
 * Room entity for a user auto-sort rule. [keyword] is matched
 * against recognized text; matches file into [folderId] (or by
 * [category] key when no folder is bound).
 */
@Entity(
    tableName = "rules",
    indices = [Index(value = ["folderId"])]
)
data class RuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val keyword: String,
    val folderId: Long? = null,
    val category: String? = null,
    val isEnabled: Boolean = true,
    val sortOrder: Int = 0,
    val createdAtMillis: Long
)

fun RuleEntity.toDomain(): Rule = Rule(
    id = id,
    name = name,
    keyword = keyword,
    folderId = folderId,
    category = category,
    isEnabled = isEnabled,
    sortOrder = sortOrder,
    createdAtMillis = createdAtMillis
)

fun Rule.toEntity(): RuleEntity = RuleEntity(
    id = id,
    name = name,
    keyword = keyword,
    folderId = folderId,
    category = category,
    isEnabled = isEnabled,
    sortOrder = sortOrder,
    createdAtMillis = createdAtMillis
)
