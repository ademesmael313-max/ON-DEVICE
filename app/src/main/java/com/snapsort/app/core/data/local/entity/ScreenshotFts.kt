package com.snapsort.app.core.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts5
import androidx.room.PrimaryKey

/**
 * FTS5 virtual table backing full-text search over recognized text,
 * tag names, and folder names. Rows are kept in sync by
 * [com.snapsort.app.core.data.local.dao.ScreenshotFtsDao] whenever a
 * screenshot row changes. [rowid] is the FTS row id and also the
 * screenshot id so joins stay simple.
 *
 * Tokenizer is unicode61 (the FTS5 default, spelled out so the
 * schema is explicit): unicode letters are kept together,
 * punctuation acts as a separator, matching is case-insensitive,
 * and diacritics are stripped — so "cafe" finds "café" and
 * non-English text (e.g. Amharic) tokenizes per word instead of
 * per character. Switched from FTS4's default `simple` tokenizer
 * in DB v5 (see MIGRATION_4_5, which rebuilds the index).
 */
// @Fts5 removed temporarily for KSP bisect (diagnostic only)
@Entity(tableName = "screenshots_fts")
data class ScreenshotFts(
    @PrimaryKey @ColumnInfo(name = "rowid") val rowid: Long,
    val ocrText: String,
    val tagsText: String,
    val folderName: String
)
