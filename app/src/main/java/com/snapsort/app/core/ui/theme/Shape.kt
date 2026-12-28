package com.snapsort.app.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Shape tokens. The system leans large and soft: cards use [Card]
 * (24.dp), sheets/dialogs [ExtraLarge], chips/buttons [Medium].
 */
object SnapSortShapeTokens {
    val ExtraSmall = RoundedCornerShape(8.dp)
    val Small = RoundedCornerShape(12.dp)
    val Medium = RoundedCornerShape(16.dp)
    val Large = RoundedCornerShape(24.dp)
    val ExtraLarge = RoundedCornerShape(32.dp)
    val Full = RoundedCornerShape(percent = 50)
}

/** Material 3 shape scale wired into the theme. */
val SnapSortShapes = Shapes(
    extraSmall = SnapSortShapeTokens.ExtraSmall,
    small = SnapSortShapeTokens.Small,
    medium = SnapSortShapeTokens.Medium,
    large = SnapSortShapeTokens.Large,
    extraLarge = SnapSortShapeTokens.ExtraLarge
)
