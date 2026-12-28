package com.snapsort.app.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.snapsort.app.core.data.preferences.UserPreferencesRepository
import com.snapsort.app.core.data.repository.FolderRepositoryImpl
import com.snapsort.app.domain.model.Folder
import com.snapsort.app.domain.model.ScanProgress
import com.snapsort.app.domain.repository.FolderRepository
import com.snapsort.app.domain.repository.ScanProgressRepository
import com.snapsort.app.domain.repository.ScreenshotRepository
import com.snapsort.app.domain.repository.ScreenshotScannerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Onboarding ViewModel: permission-requested flag, the live
 * first-scan (total found, folder counts, scan progress), scan
 * triggering, and completion marking.
 */
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val screenshotScannerRepository: ScreenshotScannerRepository,
    screenshotRepository: ScreenshotRepository,
    folderRepositoryImpl: FolderRepositoryImpl,
    scanProgressRepository: ScanProgressRepository
) : ViewModel() {

    private val folderRepository: FolderRepository = folderRepositoryImpl

    init {
        viewModelScope.launch { folderRepositoryImpl.ensureBuiltIns() }
    }

    val mediaPermissionRequested: StateFlow<Boolean> =
        userPreferencesRepository.mediaPermissionRequested
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = false
            )

    val totalFound: StateFlow<Int> =
        screenshotRepository.observeCount()
            .catch { emit(0) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = 0
            )

    val folders: StateFlow<List<Folder>> =
        folderRepository.observeAll()
            .catch { emit(emptyList()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    val scanProgress: StateFlow<ScanProgress> =
        scanProgressRepository.observeProgress()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = ScanProgress.Idle
            )

    private var firstScanStarted = false

    /** Kicks the gallery scan exactly once for the first-scan step. */
    fun startFirstScan() {
        if (firstScanStarted) return
        firstScanStarted = true
        screenshotScannerRepository.scanNow()
    }

    fun markMediaPermissionRequested() {
        viewModelScope.launch {
            userPreferencesRepository.setMediaPermissionRequested(true)
        }
    }

    fun onFinished() {
        viewModelScope.launch {
            userPreferencesRepository.setOnboardingCompleted(true)
        }
    }
}
