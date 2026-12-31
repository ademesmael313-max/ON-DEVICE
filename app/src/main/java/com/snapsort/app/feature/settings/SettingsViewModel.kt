package com.snapsort.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.snapsort.app.core.data.preferences.UserPreferencesRepository
import com.snapsort.app.domain.model.ReducedMotionMode
import com.snapsort.app.domain.model.ScanProgress
import com.snapsort.app.domain.model.ThemeMode
import com.snapsort.app.domain.repository.BillingRepository
import com.snapsort.app.domain.repository.ScanProgressRepository
import com.snapsort.app.domain.repository.ScreenshotRepository
import com.snapsort.app.domain.repository.ScreenshotScannerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** UI state for Settings. */
data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val reducedMotionMode: ReducedMotionMode = ReducedMotionMode.SYSTEM,
    val customFolders: Set<String> = emptySet(),
    val notificationsEnabled: Boolean = true,
    val isPro: Boolean = false
)

/**
 * Settings ViewModel. Writes flow through the repositories and back
 * into [uiState] as a single source of truth (UDF). Detected
 * screenshot folders are refreshed on demand from MediaStore.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val screenshotScannerRepository: ScreenshotScannerRepository,
    private val screenshotRepository: ScreenshotRepository,
    private val scanProgressRepository: ScanProgressRepository,
    private val billingRepository: BillingRepository
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        userPreferencesRepository.themeMode,
        userPreferencesRepository.reducedMotionMode,
        userPreferencesRepository.customScreenshotFolders,
        userPreferencesRepository.notificationsEnabled,
        billingRepository.state.map { it.isPro }
    ) { theme, motion, customFolders, notifications, isPro ->
        SettingsUiState(
            themeMode = theme,
            reducedMotionMode = motion,
            customFolders = customFolders,
            notificationsEnabled = notifications,
            isPro = isPro
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    private val _detectedFolders = MutableStateFlow<List<String>>(emptyList())
    val detectedFolders: StateFlow<List<String>> = _detectedFolders.asStateFlow()

    fun refreshDetectedFolders() {
        viewModelScope.launch {
            _detectedFolders.value = runCatching {
                screenshotScannerRepository.discoverFolders()
            }.getOrDefault(emptyList())
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            userPreferencesRepository.setThemeMode(mode)
        }
    }

    fun setReducedMotionMode(mode: ReducedMotionMode) {
        viewModelScope.launch {
            userPreferencesRepository.setReducedMotionMode(mode)
        }
    }

    fun addCustomFolder(path: String) {
        viewModelScope.launch {
            screenshotScannerRepository.addCustomFolder(path)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setNotificationsEnabled(enabled)
        }
    }

    /** Re-runs gallery discovery/indexing (OCR + classification follow). */
    fun rescanLibrary() {
        screenshotScannerRepository.scanNow()
    }

    /**
     * Wipes the local library index and search history. Original
     * files in MediaStore are never touched.
     */
    fun deleteAllAppData() {
        viewModelScope.launch {
            screenshotRepository.deleteAllData()
            scanProgressRepository.setProgress(ScanProgress.Idle)
            userPreferencesRepository.clearRecentSearches()
        }
    }

    fun removeCustomFolder(path: String) {
        viewModelScope.launch {
            screenshotScannerRepository.removeCustomFolder(path)
        }
    }
}
