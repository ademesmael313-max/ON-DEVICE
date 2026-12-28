package com.snapsort.app.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.snapsort.app.R
import com.snapsort.app.core.data.preferences.UserPreferencesRepository
import com.snapsort.app.core.ui.UiState
import com.snapsort.app.domain.model.ScanProgress
import com.snapsort.app.domain.model.Screenshot
import com.snapsort.app.domain.repository.ScanProgressRepository
import com.snapsort.app.domain.repository.ScreenshotRepository
import com.snapsort.app.domain.repository.ScreenshotScannerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Home ViewModel — the reference example of the sealed [UiState]
 * pattern used across features.
 *
 * The repository flow is mapped to [UiState.Content] when rows exist
 * and [UiState.Empty] when the table is empty; any failure becomes
 * [UiState.Error] with a generic string resource (exception details
 * are never surfaced to the UI). Also surfaces scan progress and
 * the persisted "permission requested before" flag, and triggers
 * manual scans. All disk work stays in repositories/workers on
 * background dispatchers.
 */
@HiltViewModel
class HomeViewModel @Inject constructor(
    screenshotRepository: ScreenshotRepository,
    scanProgressRepository: ScanProgressRepository,
    private val screenshotScannerRepository: ScreenshotScannerRepository,
    private val userPreferencesRepository: UserPreferencesRepository
) : ViewModel() {

    val uiState: StateFlow<UiState<List<Screenshot>>> =
        screenshotRepository.observeAll()
            .map { screenshots ->
                if (screenshots.isEmpty()) {
                    UiState.Empty
                } else {
                    UiState.Content(screenshots)
                }
            }
            .catch {
                emit(UiState.Error(R.string.common_error_generic))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = UiState.Loading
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
