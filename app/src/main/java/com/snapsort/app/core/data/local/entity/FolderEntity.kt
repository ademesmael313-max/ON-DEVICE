package com.snapsort.app.core.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.snapsort.app.domain.model.Folder

/** Room entity for a sort folder. */
@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconName: String,
    val colorArgb: Int,
    val isBuiltIn: Boolean,
    val sortOrder: Int,
    val createdAtMillis: Long
)

fun FolderEntity.toDomain(screenshotCount: Int = 0): Folder = Folder(
    id = id,
    name = name,
    iconName = iconName,
    colorArgb = colorArgb,
    isBuiltIn = isBuiltIn,
    sortOrder = sortOrder,
    screenshotCount = screenshotCount
)
