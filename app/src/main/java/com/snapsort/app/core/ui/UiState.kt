package com.snapsort.app.core.ui

import androidx.annotation.StringRes

/**
 * Sealed UI state shared by every feature ViewModel.
 *
 * A ViewModel exposes a single `StateFlow<UiState<...>>` (UDF: the
 * UI renders the state, events flow back up). Screens switch
 * exhaustively over the four cases:
 *
 * - [Loading] — work in progress, show a progress indicator.
 * - [Content] — data is ready to display.
 * - [Empty] — the request succeeded but there is nothing to show.
 * - [Error] — something failed; [Error.messageRes] is a string
 *   resource id so no exception text (which could contain
 *   recognized screenshot text) ever reaches the UI or logs.
 */
sealed interface UiState<out T> {

    /** Initial / in-progress state. */
    data object Loading : UiState<Nothing>

    /** Data loaded successfully and ready to render. */
    data class Content<T>(val data: T) : UiState<T>

    /** Load succeeded, but there is no content to show. */
    data object Empty : UiState<Nothing>

    /** Load failed. [messageRes] points at generic user-facing copy. */
    data class Error(@StringRes val messageRes: Int) : UiState<Nothing>
}
