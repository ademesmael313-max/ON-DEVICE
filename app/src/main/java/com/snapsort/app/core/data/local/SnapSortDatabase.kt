package com.snapsort.app.core.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.snapsort.app.core.data.local.dao.FolderDao
import com.snapsort.app.core.data.local.dao.ScreenshotDao
import com.snapsort.app.core.data.local.dao.ScreenshotFtsDao
import com.snapsort.app.core.data.local.dao.TagDao
import com.snapsort.app.core.data.local.entity.FolderEntity
import com.snapsort.app.core.data.local.entity.ScreenshotEntity
import com.snapsort.app.core.data.local.entity.ScreenshotFts
import com.snapsort.app.core.data.local.entity.ScreenshotTagCrossRef
import com.snapsort.app.core.data.local.entity.TagEntity

/**
 * App database. Version 1. Schema export is disabled for Phase 1;
 * enable it (and check in the schema JSON) before the first release.
 */
@Database(
    entities = [
        ScreenshotEntity::class,
        FolderEntity::class,
        TagEntity::class,
        ScreenshotTagCrossRef::class,
        ScreenshotFts::class
    ],
    version = 1,
    exportSchema = false
)
abstract class SnapSortDatabase : RoomDatabase() {

    abstract fun screenshotDao(): ScreenshotDao
    abstract fun folderDao(): FolderDao
    abstract fun tagDao(): TagDao
    abstract fun screenshotFtsDao(): ScreenshotFtsDao

    companion object {
        const val DATABASE_NAME = "snapsort.db"

        fun create(context: Context): SnapSortDatabase =
            Room.databaseBuilder(context, SnapSortDatabase::class.java, DATABASE_NAME)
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
