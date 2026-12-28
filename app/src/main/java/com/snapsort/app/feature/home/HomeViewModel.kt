package com.snapsort.app.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.snapsort.app.domain.model.Screenshot
import com.snapsort.app.domain.repository.ScreenshotRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** UI state for Home. Scanning/OCR state arrives in Phase 2. */
data class HomeUiState(
    val screenshots: List<Screenshot> = emptyList(),
    val isLoading: Boolean = true
)

/**
 * Home ViewModel. Exposes screenshots as a StateFlow; all disk work
 * stays in the repository on background dispatchers.
 */
@HiltViewModel
class HomeViewModel @Inject constructor(
    screenshotRepository: ScreenshotRepository
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = screenshotRepository.observeAll()
        .map { screenshots -> HomeUiState(screenshots = screenshots, isLoading = false) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HomeUiState(isLoading = true)
        )
}
