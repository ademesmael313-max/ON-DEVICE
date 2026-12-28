package com.snapsort.app

import android.app.Application
import com.snapsort.app.core.data.repository.FolderRepositoryImpl
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Application entry point. Hilt owns the dependency graph; no OCR,
 * disk, or network work happens here. Built-in folders are seeded
 * on a background dispatcher at startup so the Folders screen is
 * never empty on first launch.
 *
 * WorkManager is intentionally not wired in Phase 1 (no background
 * scanning worker yet); it is declared in the version catalog and
 * will be integrated in Phase 2.
 */
@HiltAndroidApp
class SnapSortApp : Application() {

    @Inject
    lateinit var folderRepository: FolderRepositoryImpl

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        appScope.launch { folderRepository.ensureBuiltIns() }
    }
}
