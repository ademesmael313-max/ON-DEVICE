package com.snapsort.app.feature.folderdetail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.snapsort.app.core.data.preferences.UserPreferencesRepository
import com.snapsort.app.domain.model.Folder
import com.snapsort.app.domain.model.Screenshot
import com.snapsort.app.domain.model.ScreenshotSort
import com.snapsort.app.domain.repository.FolderRepository
import com.snapsort.app.domain.repository.ScreenshotRepository
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.snapsort.app.navigation.FolderDestination
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Single-select filter for the folder grid. */
enum class FolderItemFilter {
    ALL,
    FAVORITES,
    WITH_TEXT
}

/**
 * Folder detail ViewModel.
 *
 * The grid is **paged** (`cachedIn` keeps pages across rotation);
 * sort/filter changes recreate the paging stream. Multi-select
 * state lives here so rotation and process recreation keep the
 * user's selection. Batch actions (favorite/archive/remove from
 * library index) run on the IO dispatcher via the repository.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class FolderDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    folderRepository: FolderRepository,
    private val screenshotRepository: ScreenshotRepository,
    private val userPreferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val folderId: Long = savedStateHandle.toRoute<FolderDestination>().folderId

    val folder: StateFlow<Folder?> =
        folderRepository.observeAll()
            .map { folders -> folders.firstOrNull { it.id == folderId } }
            .catch { emit(null) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = null
            )

    private val sortState = MutableStateFlow(ScreenshotSort.NEWEST_FIRST)
    val sort: StateFlow<ScreenshotSort> = sortState.asStateFlow()

    private val filterState = MutableStateFlow(FolderItemFilter.ALL)
    val filter: StateFlow<FolderItemFilter> = filterState.asStateFlow()

    private val _selectedIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedIds: StateFlow<Set<Long>> = _selectedIds.asStateFlow()

    val paging: StateFlow<PagingData<Screenshot>> =
        kotlinx.coroutines.flow.combine(sortState, filterState) { sort, filter ->
            sort to filter
        }.flatMapLatest { (sort, filter) ->
            screenshotRepository.pagingByFolder(
                folderId = folderId,
                sort = sort,
                favoritesOnly = filter == FolderItemFilter.FAVORITES,
                hasTextOnly = filter == FolderItemFilter.WITH_TEXT
            )
        }.catch { emit(PagingData.empty()) }
            .cachedIn(viewModelScope)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = PagingData.empty()
            )

    val mediaPermissionRequested: StateFlow<Boolean> =
        userPreferencesRepository.mediaPermissionRequested
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = false
            )

    fun markMediaPermissionRequested() {
        viewModelScope.launch {
            userPreferencesRepository.setMediaPermissionRequested(true)
        }
    }

    fun setSort(sort: ScreenshotSort) {
        sortState.value = sort
    }

    fun setFilter(filter: FolderItemFilter) {
        filterState.value = filter
    }

    /** Long-press enters selection mode; taps toggle within it. */
    fun toggleSelection(screenshotId: Long) {
        val current = _selectedIds.value
        _selectedIds.value = if (screenshotId in current) {
            current - screenshotId
        } else {
            current + screenshotId
        }
    }

    fun startSelection(screenshotId: Long) {
        if (_selectedIds.value.isEmpty()) {
            _selectedIds.value = setOf(screenshotId)
        } else {
            toggleSelection(screenshotId)
        }
    }

    fun clearSelection() {
        _selectedIds.value = emptySet()
    }

    /** Favorites everything selected — or unfavorites when all already are. */
    fun toggleFavoriteSelected() {
        val ids = _selectedIds.value
        if (ids.isEmpty()) return
        viewModelScope.launch {
            var target: Boolean? = null
            for (id in ids) {
                val screenshot = screenshotRepository.getById(id) ?: continue
                if (target == null) target = !screenshot.isFavorite
                screenshotRepository.setFavorite(id, target)
            }
            clearSelection()
        }
    }

    fun archiveSelected() {
        val ids = _selectedIds.value
        viewModelScope.launch {
            ids.forEach { screenshotRepository.setArchived(it, true) }
            clearSelection()
        }
    }

    /**
     * User-initiated "Remove from SnapSort": deletes the index
     * rows (with all dependents) and remembers the media ids so
     * rescans skip them forever. Original files stay untouched.
     */
    fun deleteSelected() {
        val ids = _selectedIds.value
        viewModelScope.launch {
            ids.forEach { screenshotRepository.removeFromIndex(it) }
            clearSelection()
        }
    }
}
