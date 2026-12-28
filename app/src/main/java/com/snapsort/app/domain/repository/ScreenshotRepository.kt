package com.snapsort.app.domain.repository

import com.snapsort.app.domain.model.Screenshot
import kotlinx.coroutines.flow.Flow

/**
 * Screenshot data access. Phase 1 exposes database reads/writes only;
 * MediaStore scanning and OCR land in Phase 2 behind this interface.
 */
interface ScreenshotRepository {

    fun observeAll(): Flow<List<Screenshot>>

    fun observeByFolder(folderId: Long): Flow<List<Screenshot>>

    fun search(query: String): Flow<List<Screenshot>>

    suspend fun getById(id: Long): Screenshot?

    suspend fun count(): Int
}
