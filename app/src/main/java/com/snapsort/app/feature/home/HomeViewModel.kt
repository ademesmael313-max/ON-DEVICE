package com.snapsort.app.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.snapsort.app.core.data.preferences.UserPreferencesRepository
import com.snapsort.app.domain.model.Folder
import com.snapsort.app.domain.model.ScanProgress
import com.snapsort.app.domain.model.Screenshot
import com.snapsort.app.domain.repository.FolderRepository
import com.snapsort.app.domain.repository.ScanProgressRepository
import com.snapsort.app.domain.repository.ScreenshotRepository
import com.snapsort.app.domain.repository.ScreenshotScannerRepository
import androidx.paging.PagingData
import androidx.paging.cachedIn
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Home ViewModel.
 *
 * - Category cards: folders with animated counts from
 *   [FolderRepository.observeAll] (Room computes the counts).
 * - "Recent" grid: **paged** newest-first stream (40/page) —
 *   the whole table is never materialized, so 5,000+ libraries
 *   scroll smoothly. [recentPaging] is `cachedIn` the VM scope,
 *   so paging state survives rotation.
 * - Scan progress + the persisted permission-requested flag for
 *   the banner; manual scans enqueue the gallery scanner.
 */
@HiltViewModel
class HomeViewModel @Inject constructor(
    screenshotRepository: ScreenshotRepository,
    scanProgressRepository: ScanProgressRepository,
    folderRepository: FolderRepository,
    private val screenshotScannerRepository: ScreenshotScannerRepository,
    private val userPreferencesRepository: UserPreferencesRepository
) : ViewModel() {

    val folders: StateFlow<List<Folder>> =
        folderRepository.observeAll()
            .catch { emit(emptyList()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    val totalCount: StateFlow<Int> =
        screenshotRepository.observeCount()
            .catch { emit(0) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = 0
            )

    val recentPaging: StateFlow<PagingData<Screenshot>> =
        screenshotRepository.pagingAll()
            .catch { emit(PagingData.empty()) }
            .cachedIn(viewModelScope)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = PagingData.empty()
            )

    val scanProgress: StateFlow<ScanProgress> =
        scanProgressRepository.observeProgress()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = ScanProgress.Idle
            )

    val mediaPermissionRequested: StateFlow<Boolean> =
        userPreferencesRepository.mediaPermissionRequested
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = false
            )

    fun scanNow() {
        screenshotScannerRepository.scanNow()
    }

    fun markMediaPermissionRequested() {
        viewModelScope.launch {
            userPreferencesRepository.setMediaPermissionRequested(true)
        }
    }
}
