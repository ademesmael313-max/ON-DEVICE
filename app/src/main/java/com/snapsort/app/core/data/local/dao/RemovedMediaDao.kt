package com.snapsort.app.core.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.snapsort.app.core.data.local.entity.RemovedMediaEntity

/** User-removed media ids (see [RemovedMediaEntity]). */
@Dao
interface RemovedMediaDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: RemovedMediaEntity)

    @Query("SELECT mediaStoreId FROM removed_media")
    suspend fun getAllIds(): List<Long>

    @Query("DELETE FROM removed_media")
    suspend fun clearAll()
}
