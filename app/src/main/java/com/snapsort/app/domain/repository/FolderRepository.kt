package com.snapsort.app.domain.repository

import com.snapsort.app.domain.model.Folder
import kotlinx.coroutines.flow.Flow

/** Folder data access. */
interface FolderRepository {

    fun observeAll(): Flow<List<Folder>>

    suspend fun getById(id: Long): Folder?
}
