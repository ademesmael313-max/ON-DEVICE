package com.snapsort.app.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.snapsort.app.domain.model.Screenshot
import com.snapsort.app.domain.repository.ScreenshotRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/** UI state for Search. */
data class SearchUiState(
    val query: String = "",
    val results: List<Screenshot> = emptyList(),
    val isSearching: Boolean = false
)

/**
 * Search ViewModel. The query is debounced (300ms) so typing stays
 * smooth and FTS queries are not issued per keystroke. All disk work
 * runs in the repository on background dispatchers.
 */
@OptIn(FlowPreview::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    screenshotRepository: ScreenshotRepository
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")
    private val isSearching = MutableStateFlow(false)

    val uiState: StateFlow<SearchUiState> = combine(
        queryFlow.debounce(300),
        screenshotRepository.observeAll(),
        isSearching
    ) { rawQuery, all, searching ->
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) {
            SearchUiState(
                query = rawQuery,
                results = emptyList(),
                isSearching = false
            )
        } else {
            val results = all.filter { screenshot ->
                matches(screenshot, trimmed)
            }
            SearchUiState(
                query = rawQuery,
                results = results,
                isSearching = searching && trimmed.isNotEmpty()
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SearchUiState()
    )

    fun onQueryChange(query: String) {
        queryFlow.update { query }
    }

    private fun matches(screenshot: Screenshot, query: String): Boolean {
        val q = query.lowercase()
        return screenshot.displayName.lowercase().contains(q) ||
            screenshot.ocrText.lowercase().contains(q) ||
            (screenshot.classification?.lowercase()?.contains(q) ?: false)
    }
}
