package com.snapsort.app.domain.repository

import kotlinx.coroutines.flow.Flow

/**
 * Gallery-scanning controls: which folders count as screenshot
 * folders, and triggering scans. The actual indexing work runs in
 * WorkManager (see the data layer); this contract is the UI-facing
 * surface. Folders are normalized relative paths (trailing slash).
 */
interface ScreenshotScannerRepository {

    /** Folders the user added manually (in addition to detected ones). */
    fun observeCustomFolders(): Flow<Set<String>>

    /** Screenshot-looking folders currently present in MediaStore. */
    suspend fun discoverFolders(): List<String>

    suspend fun addCustomFolder(path: String)

    suspend fun removeCustomFolder(path: String)

    /** Enqueue a one-time scan (coalesced if one is already pending). */
    fun scanNow()
}
