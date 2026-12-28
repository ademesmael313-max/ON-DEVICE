package com.snapsort.app.core.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * SnapSort color tokens.
 *
 * Direction: calm and premium. Light mode sits on a warm off-white;
 * dark mode drops to a deep ink. One electric violet is the brand
 * accent everywhere; each built-in category owns a distinct color
 * (see [CategoryColors]) so folders are recognizable at a glance.
 *
 * Full light/dark schemes are assembled from these values in
 * `Theme.kt`. When dynamic color is enabled (Android 12+), the
 * system palette replaces these — the violet direction still reads
 * through the user's own wallpaper palette.
 */

// --- Electric violet (brand accent) ---
val VioletPrimary = Color(0xFF6D28D9)
val VioletOnPrimary = Color(0xFFFFFFFF)
val VioletPrimaryContainer = Color(0xFFEDE9FE)
val VioletOnPrimaryContainer = Color(0xFF4C1D95)
val VioletPrimaryDark = Color(0xFFC4B5FD)
val VioletOnPrimaryDark = Color(0xFF2E1065)
val VioletPrimaryContainerDark = Color(0xFF4C1D95)
val VioletOnPrimaryContainerDark = Color(0xFFEDE9FE)

// --- Light: warm neutrals ---
val WarmBackground = Color(0xFFFAF6F0)
val WarmOnBackground = Color(0xFF1C1917)
val WarmSurface = Color(0xFFFFFFFF)
val WarmOnSurface = Color(0xFF1C1917)
val WarmSurfaceVariant = Color(0xFFF1EAE2)
val WarmOnSurfaceVariant = Color(0xFF57534E)
val WarmOutline = Color(0xFFD8CFC4)
val WarmOutlineVariant = Color(0xFFE7DFD4)
val WarmSecondaryContainer = Color(0xFFEFEBE3)
val WarmOnSecondaryContainer = Color(0xFF44403C)

// --- Dark: deep ink ---
val InkBackground = Color(0xFF0D0D12)
val InkOnBackground = Color(0xFFF4F0E8)
val InkSurface = Color(0xFF16161F)
val InkOnSurface = Color(0xFFF4F0E8)
val InkSurfaceVariant = Color(0xFF232130)
val InkOnSurfaceVariant = Color(0xFFC9C4DC)
val InkOutline = Color(0xFF3C3850)
val InkOutlineVariant = Color(0xFF2C2A3C)
val InkSecondaryContainer = Color(0xFF272536)
val InkOnSecondaryContainer = Color(0xFFE7E2F2)

// --- Category palette (built-in folders) ---
/** Distinct color per category, keyed by the folder's stored icon name. */
object CategoryColors {
    val Receipts = Color(0xFF6D28D9) // electric violet
    val Addresses = Color(0xFF0F766E) // deep teal
    val Transfers = Color(0xFFD97706) // amber
    val Notes = Color(0xFFDB2777) // rose
    val Chats = Color(0xFF0284C7) // sky
    val Codes = Color(0xFFEA580C) // orange
    val Other = Color(0xFF64748B) // slate
    val NeedsReview = Color(0xFFDC2626) // red

    /** Fallback rotation for user-created folders. */
    val CustomPalette: List<Color> = listOf(
        Color(0xFF2563EB), // blue
        Color(0xFF0891B2), // cyan
        Color(0xFF65A30D), // lime
        Color(0xFF9333EA), // purple
        Color(0xFFEA580C), // orange
        Color(0xFF475569) // slate
    )

    fun forIconName(iconName: String, fallbackIndex: Int = 0): Color =
        when (iconName) {
            "receipt" -> Receipts
            "location" -> Addresses
            "payments" -> Transfers
            "note" -> Notes
            "chat" -> Chats
            "ticket" -> Codes
            "other" -> Other
            "review" -> NeedsReview
            else -> CustomPalette[
                ((fallbackIndex % CustomPalette.size) + CustomPalette.size) %
                    CustomPalette.size
            ]
        }
}
