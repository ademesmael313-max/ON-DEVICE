package com.snapsort.app.core.ui.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Spacing tokens. Screens use generous spacing: [Screen] inset for
 * page edges, [Lg]/[Xl] between sections, [Md] between cards.
 */
object Spacing {
    val Xs: Dp = 4.dp
    val Sm: Dp = 8.dp
    val Md: Dp = 12.dp
    val Lg: Dp = 16.dp
    val Xl: Dp = 24.dp
    val Xxl: Dp = 32.dp

    /** Standard page edge inset. */
    val Screen: Dp = 20.dp
}

/** Elevation tokens (dp), mapped onto Material tonal elevations. */
object SnapSortElevation {
    val None: Dp = 0.dp
    val Low: Dp = 1.dp
    val Medium: Dp = 3.dp
    val High: Dp = 6.dp
}
