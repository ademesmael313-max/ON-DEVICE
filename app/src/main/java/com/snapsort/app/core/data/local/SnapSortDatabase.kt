package com.snapsort.app.core.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.snapsort.app.core.data.local.dao.FolderDao
import com.snapsort.app.core.data.local.dao.ScreenshotDao
import com.snapsort.app.core.data.local.dao.ScreenshotFtsDao
import com.snapsort.app.core.data.local.dao.ExtractedFieldDao
import com.snapsort.app.core.data.local.dao.RuleDao
import com.snapsort.app.core.data.local.dao.TagDao
import com.snapsort.app.core.data.local.dao.OcrLineDao
import com.snapsort.app.core.data.local.entity.OcrLineEntity
import com.snapsort.app.core.data.local.migrations.MIGRATION_1_2
import com.snapsort.app.core.data.local.migrations.MIGRATION_2_3
import com.snapsort.app.core.data.local.entity.FolderEntity
import com.snapsort.app.core.data.local.entity.ScreenshotEntity
import com.snapsort.app.core.data.local.entity.ScreenshotFts
import com.snapsort.app.core.data.local.entity.ExtractedFieldEntity
import com.snapsort.app.core.data.local.entity.RuleEntity
import com.snapsort.app.core.data.local.entity.ScreenshotTag
import com.snapsort.app.core.data.local.entity.TagEntity

/**
 * App database, version 3.
 *
 * v1: screenshots/folders/tags + FTS4 search table.
 * v2 (Phase 3): `ocrStatus` + `category` on screenshots, new
 * `rules` and `extracted_fields` tables (see `MIGRATION_1_2`).
 * v3 (Phase 5): `ocrAttempts` retry counter + `ocr_lines` table
 * for bounding boxes (see `MIGRATION_2_3`).
 * Schemas are exported to `app/schemas/` and covered by
 * migration tests; never use destructive fallback.
 */
@Database(
    entities = [
        ScreenshotEntity::class,
        FolderEntity::class,
        TagEntity::class,
        ScreenshotTag::class,
        ScreenshotFts::class,
        RuleEntity::class,
        ExtractedFieldEntity::class,
        OcrLineEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class SnapSortDatabase : RoomDatabase() {

    abstract fun screenshotDao(): ScreenshotDao
    abstract fun folderDao(): FolderDao
    abstract fun tagDao(): TagDao
    abstract fun screenshotFtsDao(): ScreenshotFtsDao
    abstract fun ruleDao(): RuleDao
    abstract fun extractedFieldDao(): ExtractedFieldDao
    abstract fun ocrLineDao(): OcrLineDao

    companion object {
        const val DATABASE_NAME = "snapsort.db"

        fun create(context: Context): SnapSortDatabase =
            Room.databaseBuilder(context, SnapSortDatabase::class.java, DATABASE_NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}

/** Built-in folder definitions. Ids are stable across installs. */
object BuiltInFolders {
    const val RECEIPTS_ID = 1L
    const val ADDRESSES_ID = 2L
    const val TRANSFERS_ID = 3L
    const val NOTES_ID = 4L

    fun defaults(nowMillis: Long): List<FolderEntity> = listOf(
        FolderEntity(
            id = RECEIPTS_ID,
            name = "Receipts",
            iconName = "receipt",
            colorArgb = 0xFF6D28D9.toInt(),
            isBuiltIn = true,
            sortOrder = 0,
            createdAtMillis = nowMillis
        ),
        FolderEntity(
            id = ADDRESSES_ID,
            name = "Addresses",
            iconName = "location",
            colorArgb = 0xFF0F766E.toInt(),
            isBuiltIn = true,
            sortOrder = 1,
            createdAtMillis = nowMillis
        ),
        FolderEntity(
            id = TRANSFERS_ID,
            name = "Transfers",
            iconName = "payments",
            colorArgb = 0xFFD97706.toInt(),
            isBuiltIn = true,
            sortOrder = 2,
            createdAtMillis = nowMillis
        ),
        FolderEntity(
            id = NOTES_ID,
            name = "Notes",
            iconName = "note",
            colorArgb = 0xFFDB2777.toInt(),
            isBuiltIn = true,
            sortOrder = 3,
            createdAtMillis = nowMillis
        )
    )
}
