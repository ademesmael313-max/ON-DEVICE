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
import com.snapsort.app.core.data.local.dao.RemovedMediaDao
import com.snapsort.app.core.data.local.dao.OcrLineDao
import com.snapsort.app.core.data.local.entity.OcrLineEntity
import com.snapsort.app.core.data.local.migrations.MIGRATION_1_2
import com.snapsort.app.core.data.local.migrations.MIGRATION_2_3
import com.snapsort.app.core.data.local.migrations.MIGRATION_3_4
import com.snapsort.app.core.data.local.migrations.MIGRATION_4_5
import com.snapsort.app.core.data.local.migrations.MIGRATION_5_6
import com.snapsort.app.core.data.local.migrations.MIGRATION_6_7
import com.snapsort.app.domain.model.ScreenshotCategory
import com.snapsort.app.core.data.local.entity.FolderEntity
import com.snapsort.app.core.data.local.entity.ScreenshotEntity
import com.snapsort.app.core.data.local.entity.ScreenshotFts
import com.snapsort.app.core.data.local.entity.ExtractedFieldEntity
import com.snapsort.app.core.data.local.entity.RuleEntity
import com.snapsort.app.core.data.local.entity.ScreenshotTag
import com.snapsort.app.core.data.local.entity.TagEntity
import com.snapsort.app.core.data.local.entity.RemovedMediaEntity

/**
 * App database, version 7.
 *
 * v1: screenshots/folders/tags + FTS search table.
 * v2 (Phase 3): `ocrStatus` + `category` on screenshots, new
 * `rules` and `extracted_fields` tables (see `MIGRATION_1_2`).
 * v3 (Phase 5): `ocrAttempts` retry counter + `ocr_lines` table
 * for bounding boxes (see `MIGRATION_2_3`).
 * v4 (Phase 6): classification confidence / needs-review /
 * user-corrected flags (see `MIGRATION_3_4`).
 * v5 (Phase 3 search): FTS4/simple rebuilt as FTS5/unicode61
 * (see `MIGRATION_4_5`).
 * v6 (Phase 4 scanning/data): unique `mediaStoreId` index
 * (dedupe first) + `removed_media` table (see `MIGRATION_5_6`).
 * v7 (Phase 6 rules): condition/action columns on `rules`
 * (see `MIGRATION_6_7`).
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
        OcrLineEntity::class,
        RemovedMediaEntity::class
    ],
    version = 7,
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
    abstract fun removedMediaDao(): RemovedMediaDao

    companion object {
        const val DATABASE_NAME = "snapsort.db"

        fun create(context: Context): SnapSortDatabase =
            Room.databaseBuilder(context, SnapSortDatabase::class.java, DATABASE_NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                .build()
    }
}

/** Built-in folder definitions. Ids are stable across installs. */
object BuiltInFolders {
    const val RECEIPTS_ID = 1L
    const val ADDRESSES_ID = 2L
    const val TRANSFERS_ID = 3L
    const val NOTES_ID = 4L
    const val CHATS_ID = 5L
    const val CODES_ID = 6L
    const val OTHER_ID = 7L
    const val NEEDS_REVIEW_ID = 8L

    /** Virtual folder that receives low-confidence classifications. */
    fun folderIdForCategory(category: ScreenshotCategory): Long = when (category) {
        ScreenshotCategory.RECEIPT -> RECEIPTS_ID
        ScreenshotCategory.MONEY_TRANSFER -> TRANSFERS_ID
        ScreenshotCategory.ADDRESS -> ADDRESSES_ID
        ScreenshotCategory.NOTE -> NOTES_ID
        ScreenshotCategory.CHAT -> CHATS_ID
        ScreenshotCategory.CODE_TICKET -> CODES_ID
        ScreenshotCategory.OTHER -> OTHER_ID
    }

    /** Inverse of [folderIdForCategory]; null for custom folders. */
    fun categoryForFolderId(folderId: Long): ScreenshotCategory? = when (folderId) {
        RECEIPTS_ID -> ScreenshotCategory.RECEIPT
        TRANSFERS_ID -> ScreenshotCategory.MONEY_TRANSFER
        ADDRESSES_ID -> ScreenshotCategory.ADDRESS
        NOTES_ID -> ScreenshotCategory.NOTE
        CHATS_ID -> ScreenshotCategory.CHAT
        CODES_ID -> ScreenshotCategory.CODE_TICKET
        OTHER_ID -> ScreenshotCategory.OTHER
        else -> null
    }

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
            id = CHATS_ID,
            name = "Chats",
            iconName = "chat",
            colorArgb = 0xFF0284C7.toInt(),
            isBuiltIn = true,
            sortOrder = 4,
            createdAtMillis = nowMillis
        ),
        FolderEntity(
            id = CODES_ID,
            name = "Codes and tickets",
            iconName = "ticket",
            colorArgb = 0xFFEA580C.toInt(),
            isBuiltIn = true,
            sortOrder = 5,
            createdAtMillis = nowMillis
        ),
        FolderEntity(
            id = OTHER_ID,
            name = "Other",
            iconName = "other",
            colorArgb = 0xFF64748B.toInt(),
            isBuiltIn = true,
            sortOrder = 6,
            createdAtMillis = nowMillis
        ),
        FolderEntity(
            id = NEEDS_REVIEW_ID,
            name = "Needs review",
            iconName = "review",
            colorArgb = 0xFFDC2626.toInt(),
            isBuiltIn = true,
            sortOrder = 7,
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
