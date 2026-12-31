package com.snapsort.app.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/**
 * Bridges FolderDetail's multi-selection to the host-level
 * floating bar: while a folder selection is active, the bottom
 * bar morphs into [com.snapsort.app.core.ui.components.FloatingSelectionToolbar]
 * with these actions. Owned by SnapSortNavHost; written by
 * FolderDetailScreen (which owns the ViewModel and share/confirm
 * lambdas) via update()/clear(). Action lambdas are plain vars —
 * they are only invoked from click handlers, never read during
 * composition.
 */
class FolderSelectionState {
    var count by mutableIntStateOf(0)
        private set

    var onFavorite: (() -> Unit)? = null
        private set
    var onShare: (() -> Unit)? = null
        private set
    var onArchive: (() -> Unit)? = null
        private set
    var onDelete: (() -> Unit)? = null
        private set
    var onClear: (() -> Unit)? = null
        private set

    val isActive: Boolean get() = count > 0

    fun update(
        count: Int,
        onFavorite: () -> Unit,
        onShare: () -> Unit,
        onArchive: () -> Unit,
        onDelete: () -> Unit,
        onClear: () -> Unit
    ) {
        this.count = count
        this.onFavorite = onFavorite
        this.onShare = onShare
        this.onArchive = onArchive
        this.onDelete = onDelete
        this.onClear = onClear
    }

    fun clear() {
        count = 0
        onFavorite = null
        onShare = null
        onArchive = null
        onDelete = null
        onClear = null
    }
}
