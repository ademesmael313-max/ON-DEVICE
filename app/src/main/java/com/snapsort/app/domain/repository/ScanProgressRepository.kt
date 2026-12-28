package com.snapsort.app.domain.repository

import com.snapsort.app.domain.model.ScanProgress
import kotlinx.coroutines.flow.Flow

/**
 * Scan-progress persistence (DataStore). Counts and state only —
 * screens observe it to render progress UI; no screenshot content
 * is ever stored here.
 */
interface ScanProgressRepository {

    fun observeProgress(): Flow<ScanProgress>

    suspend fun setProgress(progress: ScanProgress)

    suspend fun clear()
}
