package com.snapsort.app.core.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.PrimaryKey

/**
 * FTS4 virtual table backing full-text search over recognized text,
 * tag names, and folder names. Rows are kept in sync by
 * [com.snapsort.app.core.data.local.dao.ScreenshotFtsDao] whenever a
 * screenshot row changes. [rowid] is the FTS row id and also the
 * screenshot id so joins stay simple.
 */
@Fts4
@Entity(tableName = "screenshots_fts")
data class ScreenshotFts(
    @PrimaryKey @ColumnInfo(name = "rowid") val rowid: Long,
    val ocrText: String,
    val tagsText: String,
    val folderName: String
)
