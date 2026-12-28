package com.snapsort.app.domain.repository

import com.snapsort.app.domain.model.Folder
import kotlinx.coroutines.flow.Flow

/** Folder data access. */
interface FolderRepository {

    fun observeAll(): Flow<List<Folder>>

    suspend fun getById(id: Long): Folder?

    /** Insert or replace; returns the row id. */
    suspend fun upsert(folder: Folder): Long

    suspend fun delete(id: Long)
}
