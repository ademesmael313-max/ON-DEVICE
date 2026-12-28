package com.snapsort.app.feature.folders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.snapsort.app.core.data.repository.FolderRepositoryImpl
import com.snapsort.app.domain.model.Folder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** UI state for Folders. */
data class FoldersUiState(
    val folders: List<Folder> = emptyList(),
    val isLoading: Boolean = true,
    val hasError: Boolean = false
)

/** Folders ViewModel. Exposes folders sorted by [Folder.sortOrder]. */
@HiltViewModel
class FoldersViewModel @Inject constructor(
    folderRepository: FolderRepositoryImpl
) : ViewModel() {

    init {
        // Ensure built-in folders exist before the first emission.
        viewModelScope.launch { folderRepository.ensureBuiltIns() }
    }

    val uiState: StateFlow<FoldersUiState> = folderRepository.observeAll()
        .map { folders -> FoldersUiState(folders = folders, isLoading = false) }
        .catch {
            emit(FoldersUiState(folders = emptyList(), isLoading = false, hasError = true))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = FoldersUiState(isLoading = true)
        )
}
