package com.snapsort.app.core.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.snapsort.app.domain.model.Rule
import com.snapsort.app.domain.model.RuleActionType
import com.snapsort.app.domain.model.RuleConditionType

/**
 * Room entity for a user auto-sort rule. See [Rule] for the
 * semantics; enum-ish columns are stored as their enum names.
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
    val createdAtMillis: Long,
    @ColumnInfo(defaultValue = "'TEXT_CONTAINS'")
    val conditionType: String = RuleConditionType.TEXT_CONTAINS.name,
    val amountThreshold: Double? = null,
    @ColumnInfo(defaultValue = "'MOVE_TO_FOLDER'")
    val actionType: String = RuleActionType.MOVE_TO_FOLDER.name,
    val tagName: String? = null
)

fun RuleEntity.toDomain(): Rule = Rule(
    id = id,
    name = name,
    keyword = keyword,
    folderId = folderId,
    category = category,
    isEnabled = isEnabled,
    sortOrder = sortOrder,
    createdAtMillis = createdAtMillis,
    conditionType = RuleConditionType.entries.firstOrNull { it.name == conditionType }
        ?: RuleConditionType.TEXT_CONTAINS,
    amountThreshold = amountThreshold,
    actionType = RuleActionType.entries.firstOrNull { it.name == actionType }
        ?: RuleActionType.MOVE_TO_FOLDER,
    tagName = tagName
)

fun Rule.toEntity(): RuleEntity = RuleEntity(
    id = id,
    name = name,
    keyword = keyword,
    folderId = folderId,
    category = category,
    isEnabled = isEnabled,
    sortOrder = sortOrder,
    createdAtMillis = createdAtMillis,
    conditionType = conditionType.name,
    amountThreshold = amountThreshold,
    actionType = actionType.name,
    tagName = tagName
)
