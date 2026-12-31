package com.snapsort.app.core.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.snapsort.app.core.data.local.entity.RuleEntity
import kotlinx.coroutines.flow.Flow

/** Auto-sort rule queries. */
@Dao
interface RuleDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: RuleEntity): Long

    @Update
    suspend fun update(entity: RuleEntity)

    @Delete
    suspend fun delete(entity: RuleEntity)

    @Query("SELECT * FROM rules ORDER BY sortOrder ASC, createdAtMillis ASC")
    fun observeAll(): Flow<List<RuleEntity>>

    @Query("SELECT * FROM rules WHERE isEnabled = 1 ORDER BY sortOrder ASC, createdAtMillis ASC")
    fun observeEnabled(): Flow<List<RuleEntity>>

    @Query("SELECT * FROM rules WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): RuleEntity?

    @Query("UPDATE rules SET isEnabled = :isEnabled WHERE id = :id")
    suspend fun setEnabled(id: Long, isEnabled: Boolean)

    @Query("DELETE FROM rules WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM rules WHERE isEnabled = 1 ORDER BY sortOrder ASC, createdAtMillis ASC")
    suspend fun getEnabledList(): List<RuleEntity>

    @Query("UPDATE rules SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun updateSortOrder(id: Long, sortOrder: Int)

    @Query("SELECT COUNT(*) FROM rules")
    suspend fun count(): Int
}
