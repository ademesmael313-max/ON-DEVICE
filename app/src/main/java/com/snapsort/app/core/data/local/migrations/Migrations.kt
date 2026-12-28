package com.snapsort.app.core.data.local.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Hand-written Room migrations. Schemas are exported (see
 * `room.schemaLocation` in app/build.gradle.kts and `app/schemas/`)
 * and covered by `MigrationTest`, so every step here is verified
 * against the exported schema JSON.
 *
 * v1 -> v2 (Phase 3 data layer):
 * - `screenshots`: add `ocrStatus` (TEXT NOT NULL, default 'PENDING'
 *   for existing rows) and rename `classification` to `category`.
 *   Done with the recreate-table pattern (safe on the older SQLite
 *   builds shipped with minSdk 26, where RENAME COLUMN may not exist).
 * - New tables: `rules`, `extracted_fields` (+ their indexes).
 * - `screenshots_fts` is untouched: same FTS4 columns, rows keep
 *   matching by rowid = screenshot id.
 */
val MIGRATION_1_2: Migration = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `screenshots_new` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `mediaStoreId` INTEGER NOT NULL,
                `contentUri` TEXT NOT NULL,
                `displayName` TEXT NOT NULL,
                `dateTakenMillis` INTEGER NOT NULL,
                `dateAddedMillis` INTEGER NOT NULL,
                `width` INTEGER NOT NULL,
                `height` INTEGER NOT NULL,
                `fileSizeBytes` INTEGER NOT NULL,
                `ocrStatus` TEXT NOT NULL,
                `ocrText` TEXT NOT NULL,
                `ocrLanguage` TEXT,
                `category` TEXT,
                `folderId` INTEGER,
                `isFavorite` INTEGER NOT NULL,
                `isArchived` INTEGER NOT NULL,
                `scannedAtMillis` INTEGER
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO `screenshots_new` (
                `id`, `mediaStoreId`, `contentUri`, `displayName`,
                `dateTakenMillis`, `dateAddedMillis`, `width`, `height`,
                `fileSizeBytes`, `ocrStatus`, `ocrText`, `ocrLanguage`,
                `category`, `folderId`, `isFavorite`, `isArchived`,
                `scannedAtMillis`
            )
            SELECT
                `id`, `mediaStoreId`, `contentUri`, `displayName`,
                `dateTakenMillis`, `dateAddedMillis`, `width`, `height`,
                `fileSizeBytes`, 'PENDING', `ocrText`, `ocrLanguage`,
                `classification`, `folderId`, `isFavorite`, `isArchived`,
                `scannedAtMillis`
            FROM `screenshots`
            """.trimIndent()
        )
        db.execSQL("DROP TABLE `screenshots`")
        db.execSQL("ALTER TABLE `screenshots_new` RENAME TO `screenshots`")
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_screenshots_mediaStoreId` " +
                "ON `screenshots` (`mediaStoreId`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_screenshots_folderId` " +
                "ON `screenshots` (`folderId`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_screenshots_dateTakenMillis` " +
                "ON `screenshots` (`dateTakenMillis`)"
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `rules` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `keyword` TEXT NOT NULL,
                `folderId` INTEGER,
                `category` TEXT,
                `isEnabled` INTEGER NOT NULL,
                `sortOrder` INTEGER NOT NULL,
                `createdAtMillis` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_rules_folderId` ON `rules` (`folderId`)"
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `extracted_fields` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `screenshotId` INTEGER NOT NULL,
                `type` TEXT NOT NULL,
                `value` TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_extracted_fields_screenshotId` " +
                "ON `extracted_fields` (`screenshotId`)"
        )
    }
}
