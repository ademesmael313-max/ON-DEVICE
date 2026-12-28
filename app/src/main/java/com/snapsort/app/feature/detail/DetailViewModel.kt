package com.snapsort.app.feature.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.snapsort.app.R
import com.snapsort.app.core.data.preferences.UserPreferencesRepository
import com.snapsort.app.core.ui.UiState
import com.snapsort.app.domain.model.ExtractedField
import com.snapsort.app.domain.model.OcrLine
import com.snapsort.app.domain.model.Screenshot
import com.snapsort.app.domain.model.Tag
import com.snapsort.app.domain.repository.ExtractedFieldRepository
import com.snapsort.app.domain.repository.ScreenshotRepository
import com.snapsort.app.domain.repository.TagRepository
import com.snapsort.app.navigation.DetailDestination
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Default color for user-created tags (brand violet). */
private const val DEFAULT_TAG_COLOR_ARGB = 0xFF6D28D9.toInt()

/**
 * Detail ViewModel.
 *
 * The pager position is the source of truth: [currentId] follows
 * swipe navigation, and the screenshot / extracted fields / tags /
 * OCR lines for the visible page all derive from it via
 * `flatMapLatest`. Per-page thumbnails for swiping are loaded on
 * demand ([screenshotFor]). Tag edits refresh the visible list;
 * all mutations run through repositories on background dispatchers.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val screenshotRepository: ScreenshotRepository,
    extractedFieldRepository: ExtractedFieldRepository,
    private val tagRepository: TagRepository,
    private val userPreferencesRepository: UserPreferencesRepository
) : ViewModel() {

    val route: DetailDestination = savedStateHandle.toRoute<DetailDestination>()

    /** Ordered page ids: the tapped screenshot plus its grid neighbours. */
    val pageIds: List<Long> =
        if (route.siblingIds.contains(route.screenshotId)) {
            route.siblingIds
        } else {
            listOf(route.screenshotId) + route.siblingIds
        }

    val highlightQuery: String? = route.highlightQuery

    private val currentId = MutableStateFlow(route.screenshotId)

    val uiState: StateFlow<UiState<Screenshot>> =
        currentId.flatMapLatest { id ->
            screenshotRepository.observeById(id)
                .map { screenshot ->
                    if (screenshot == null) {
                        UiState.Error(R.string.detail_not_found_message)
                    } else {
                        UiState.Content(screenshot)
                    }
                }
                .catch { emit(UiState.Error(R.string.common_error_generic)) }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UiState.Loading
        )

    val fields: StateFlow<List<ExtractedField>> =
        currentId.flatMapLatest { id ->
            extractedFieldRepository.observeForScreenshot(id)
        }.catch { emit(emptyList()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    /** OCR lines (with boxes) for the visible page — search highlighting. */
    val lines: StateFlow<List<OcrLine>> =
        currentId.flatMapLatest { id ->
            screenshotRepository.observeOcrLines(id)
        }.catch { emit(emptyList()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    private val _tags = MutableStateFlow<List<Tag>>(emptyList())
    val tags: StateFlow<List<Tag>> = _tags

    val allTags: StateFlow<List<Tag>> =
        tagRepository.observeAll()
            .catch { emit(emptyList()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    val mediaPermissionRequested: StateFlow<Boolean> =
        userPreferencesRepository.mediaPermissionRequested
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = false
            )

    init {
        viewModelScope.launch {
            currentId.collect { id -> loadTags(id) }
        }
    }

    fun markMediaPermissionRequested() {
        viewModelScope.launch {
            userPreferencesRepository.setMediaPermissionRequested(true)
        }
    }

    fun setCurrentId(id: Long) {
        if (currentId.value != id) currentId.value = id
    }

    suspend fun screenshotFor(id: Long): Screenshot? =
        screenshotRepository.getById(id)

    fun toggleFavorite() {
        val current = (uiState.value as? UiState.Content)?.data ?: return
        viewModelScope.launch {
            screenshotRepository.setFavorite(current.id, !current.isFavorite)
        }
    }

    /** Adds (or creates) a tag by name and attaches it to the visible page. */
    fun addTag(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val screenshotId = currentId.value
        viewModelScope.launch {
            val existing = allTags.value.firstOrNull {
                it.name.equals(trimmed, ignoreCase = true)
            }
            val tagId = existing?.id
                ?: tagRepository.create(trimmed, DEFAULT_TAG_COLOR_ARGB)
            tagRepository.attachTag(screenshotId, tagId)
            loadTags(screenshotId)
        }
    }

    fun removeTag(tagId: Long) {
        val screenshotId = currentId.value
        viewModelScope.launch {
            tagRepository.detachTag(screenshotId, tagId)
            loadTags(screenshotId)
        }
    }

    private suspend fun loadTags(screenshotId: Long) {
        _tags.value = runCatching {
            tagRepository.tagsForScreenshot(screenshotId)
        }.getOrDefault(emptyList())
    }
}
