package com.snapsort.app.domain.repository

import com.snapsort.app.domain.model.Rule
import kotlinx.coroutines.flow.Flow

/** Auto-sort rule data access (Pro feature storage). */
interface RuleRepository {

    fun observeAll(): Flow<List<Rule>>

    fun observeEnabled(): Flow<List<Rule>>

    suspend fun getById(id: Long): Rule?

    /** Insert or replace; returns the row id. */
    suspend fun upsert(rule: Rule): Long

    suspend fun delete(id: Long)

    suspend fun setEnabled(id: Long, isEnabled: Boolean)

    /** Persist a new priority order (ids in desired order). */
    suspend fun reorder(idsInOrder: List<Long>)
}
