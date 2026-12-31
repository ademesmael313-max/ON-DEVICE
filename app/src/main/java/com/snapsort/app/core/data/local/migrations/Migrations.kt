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
 * - `screenshots` is deduplicated by `mediaStoreId` (earliest
 *   row wins; orphaned FTS rows for dropped duplicates are
 *   removed) and gains the UNIQUE `mediaStoreId` index the
 *   entity declares.
 * - `screenshots_fts` is otherwise untouched: same FTS4 columns,
 *   rows keep matching by rowid = screenshot id.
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
            WHERE `id` IN (
                SELECT MIN(`id`) FROM `screenshots` GROUP BY `mediaStoreId`
            )
            """.trimIndent()
        )
        // Dropped duplicates keep no FTS rows (rowid = old id).
        db.execSQL(
            "DELETE FROM `screenshots_fts` WHERE `rowid` IN " +
                "(SELECT `id` FROM `screenshots` WHERE `id` NOT IN " +
                "(SELECT `id` FROM `screenshots_new`))"
        )
        db.execSQL("DROP TABLE `screenshots`")
        db.execSQL("ALTER TABLE `screenshots_new` RENAME TO `screenshots`")
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_screenshots_mediaStoreId` " +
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


/**
 * v2 -> v3 (Phase 5 OCR pipeline):
 * - `screenshots`: add `ocrAttempts` (retry bookkeeping; existing
 *   rows start at 0). Plain ADD COLUMN with a constant default is
 *   safe on every SQLite version we ship on.
 * - New table `ocr_lines` (+ screenshot index) for line bounding
 *   boxes used to highlight search matches.
 */
val MIGRATION_2_3: Migration = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE `screenshots` ADD COLUMN `ocrAttempts` INTEGER NOT NULL DEFAULT 0"
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `ocr_lines` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `screenshotId` INTEGER NOT NULL,
                `text` TEXT NOT NULL,
                `left` INTEGER NOT NULL,
                `top` INTEGER NOT NULL,
                `right` INTEGER NOT NULL,
                `bottom` INTEGER NOT NULL,
                `blockIndex` INTEGER NOT NULL,
                `lineIndex` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_ocr_lines_screenshotId` " +
                "ON `ocr_lines` (`screenshotId`)"
        )
    }
}


/**
 * v4 -> v5 (Phase 3 search): rebuild the FTS index.
 * - `screenshots_fts` switches from FTS4 (default `simple`
 *   tokenizer) to FTS4 with `unicode61`: unicode letters stay
 *   together, punctuation separates tokens, matching is
 *   case-insensitive and diacritic-insensitive, so non-English
 *   text and accented words search correctly. Existing rows are
 *   copied through a plain backup table (the FTS tables
 *   themselves are dropped/recreated, rowids preserved), and the
 *   CREATE statement matches what Room generates from the
 *   `@Fts4(tokenizer = FtsOptions.TOKENIZER_UNICODE61)` entity so
 *   schema validation passes. (Room 2.x ships no `@Fts5`
 *   annotation -- FTS5 support arrives in Room 3 -- so FTS4 with
 *   the unicode61 tokenizer is the equivalent; `snippet()`/
 *   `MATCH` syntax used by the DAOs is compatible.)
 */
val MIGRATION_4_5: Migration = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `screenshots_fts_backup` (
                `rowid` INTEGER PRIMARY KEY NOT NULL,
                `ocrText` TEXT NOT NULL,
                `tagsText` TEXT NOT NULL,
                `folderName` TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO `screenshots_fts_backup` (`rowid`, `ocrText`, `tagsText`, `folderName`)
            SELECT `rowid`, `ocrText`, `tagsText`, `folderName` FROM `screenshots_fts`
            """.trimIndent()
        )
        db.execSQL("DROP TABLE `screenshots_fts`")
        db.execSQL(
            "CREATE VIRTUAL TABLE IF NOT EXISTS `screenshots_fts` " +
                "USING FTS4(`ocrText` TEXT NOT NULL, `tagsText` TEXT NOT NULL, " +
                "`folderName` TEXT NOT NULL, tokenize=unicode61)"
        )
        db.execSQL(
            """
            INSERT INTO `screenshots_fts` (`rowid`, `ocrText`, `tagsText`, `folderName`)
            SELECT `rowid`, `ocrText`, `tagsText`, `folderName` FROM `screenshots_fts_backup`
            """.trimIndent()
        )
        db.execSQL("DROP TABLE `screenshots_fts_backup`")
    }
}

/**
 * v3 -> v4 (Phase 6 classification):
 * - `screenshots`: add `categoryConfidence` (classifier verdict
 *   strength, 0 until first classified), `isNeedsReview` (filed
 *   in the virtual Needs review folder), and `isUserCorrected`
 *   (manual corrections always override automatic results and
 *   survive rescans). Constant defaults keep existing rows valid.
 */
val MIGRATION_3_4: Migration = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE `screenshots` ADD COLUMN `categoryConfidence` REAL NOT NULL DEFAULT 0"
        )
        db.execSQL(
            "ALTER TABLE `screenshots` ADD COLUMN `isNeedsReview` INTEGER NOT NULL DEFAULT 0"
        )
        db.execSQL(
            "ALTER TABLE `screenshots` ADD COLUMN `isUserCorrected` INTEGER NOT NULL DEFAULT 0"
        )
    }
}

/**
 * v5 -> v6 (Phase 4 scanning/data):
 * - `screenshots.mediaStoreId` index becomes UNIQUE, matching
 *   the entity. MIGRATION_1_2 created it non-unique, so upgraded
 *   databases could hold duplicate rows for one media id; those
 *   are deduped first (earliest row wins, child rows of the
 *   dropped duplicates removed with them) before the unique
 *   index is created. (MIGRATION_1_2 now creates the unique
 *   index for v1 upgrades too; this step aligns databases that
 *   already ran the old non-unique 1_2.)
 * - New `removed_media` table: media ids removed by the user
 *   that rescans must skip forever.
 */
val MIGRATION_5_6: Migration = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        val duplicateIds =
            "SELECT `id` FROM `screenshots` WHERE `id` NOT IN " +
                "(SELECT MIN(`id`) FROM `screenshots` GROUP BY `mediaStoreId`)"
        db.execSQL("DELETE FROM `ocr_lines` WHERE `screenshotId` IN ($duplicateIds)")
        db.execSQL("DELETE FROM `extracted_fields` WHERE `screenshotId` IN ($duplicateIds)")
        db.execSQL("DELETE FROM `screenshot_tags` WHERE `screenshotId` IN ($duplicateIds)")
        db.execSQL("DELETE FROM `screenshots_fts` WHERE `rowid` IN ($duplicateIds)")
        db.execSQL("DELETE FROM `screenshots` WHERE `id` IN ($duplicateIds)")

        db.execSQL("DROP INDEX IF EXISTS `index_screenshots_mediaStoreId`")
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_screenshots_mediaStoreId` " +
                "ON `screenshots` (`mediaStoreId`)"
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `removed_media` (
                `mediaStoreId` INTEGER PRIMARY KEY NOT NULL
            )
            """.trimIndent()
        )
    }
}

/**
 * v6 -> v7 (Phase 6 rules): extend `rules` with the builder's
 * condition/action model. Existing keyword rules become
 * TEXT_CONTAINS + MOVE_TO_FOLDER by default (constant defaults
 * keep every row valid); the new columns mirror the entity
 * defaults exactly (see `RuleEntity`).
 */
val MIGRATION_6_7: Migration = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE `rules` ADD COLUMN `conditionType` TEXT NOT NULL DEFAULT 'TEXT_CONTAINS'"
        )
        db.execSQL("ALTER TABLE `rules` ADD COLUMN `amountThreshold` REAL")
        db.execSQL(
            "ALTER TABLE `rules` ADD COLUMN `actionType` TEXT NOT NULL DEFAULT 'MOVE_TO_FOLDER'"
        )
        db.execSQL("ALTER TABLE `rules` ADD COLUMN `tagName` TEXT")
    }
}
