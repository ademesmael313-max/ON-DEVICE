package com.snapsort.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.snapsort.app.core.data.preferences.UserPreferencesRepository
import com.snapsort.app.domain.model.ReducedMotionMode
import com.snapsort.app.domain.model.ThemeMode
import com.snapsort.app.domain.repository.ScreenshotScannerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** UI state for Settings. */
data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val reducedMotionMode: ReducedMotionMode = ReducedMotionMode.SYSTEM,
    val customFolders: Set<String> = emptySet()
)

/**
 * Settings ViewModel. Writes flow through the repositories and back
 * into [uiState] as a single source of truth (UDF). Detected
 * screenshot folders are refreshed on demand from MediaStore.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val screenshotScannerRepository: ScreenshotScannerRepository
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        userPreferencesRepository.themeMode,
        userPreferencesRepository.reducedMotionMode,
        userPreferencesRepository.customScreenshotFolders
    ) { theme, motion, customFolders ->
        SettingsUiState(
            themeMode = theme,
            reducedMotionMode = motion,
            customFolders = customFolders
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

    fun removeCustomFolder(path: String) {
        viewModelScope.launch {
            screenshotScannerRepository.removeCustomFolder(path)
        }
    }
}
