package com.snapsort.app.navigation

import kotlinx.serialization.Serializable

/**
 * Type-safe navigation destinations (Navigation Compose 2.8+).
 *
 * Each destination is a `@Serializable` type, so call sites use
 * `navController.navigate(HomeDestination)` and
 * `composable<HomeDestination> { ... }` — no route strings to typo.
 * [DetailDestination] carries its argument as a typed property.
 */
@Serializable
data object OnboardingDestination

@Serializable
data object HomeDestination

@Serializable
data object SearchDestination

@Serializable
data object FoldersDestination

@Serializable
data class DetailDestination(
    val screenshotId: Long,
    /** Ordered neighbours for swipe-between-items (from the source grid). */
    val siblingIds: List<Long> = emptyList(),
    /** Search query to highlight in the OCR text, when opened from Search. */
    val highlightQuery: String? = null
)

@Serializable
data class FolderDestination(val folderId: Long)

@Serializable
data object RulesDestination

@Serializable
data object PaywallDestination

@Serializable
data object SettingsDestination

/** Debug-only component gallery (registered only in debug builds). */
@Serializable
data object GalleryDestination
