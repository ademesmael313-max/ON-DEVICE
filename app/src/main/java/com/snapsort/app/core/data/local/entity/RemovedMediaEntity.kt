package com.snapsort.app.core.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * MediaStore ids the user explicitly removed from SnapSort
 * ("Remove from SnapSort"). The gallery scanner skips these ids
 * on every rescan so removals survive; only "Delete all app
 * data" clears the list. Original files are never touched —
 * this is purely an index-level exclusion list.
 */
@Entity(tableName = "removed_media")
data class RemovedMediaEntity(
    @PrimaryKey val mediaStoreId: Long
)
