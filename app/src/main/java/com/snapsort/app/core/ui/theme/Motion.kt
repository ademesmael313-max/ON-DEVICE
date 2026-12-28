package com.snapsort.app.core.ui.theme

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.snapsort.app.domain.model.ReducedMotionMode

/**
 * Reduced-motion support. Screens read [LocalReducedMotion] and skip
 * non-essential animations when it is true. The effective value is
 * resolved from the user's setting plus the system animator scale.
 */
val LocalReducedMotion = compositionLocalOf { false }

val isReducedMotion: Boolean
    @Composable
    @ReadOnlyComposable
    get() = LocalReducedMotion.current

@Composable
fun rememberEffectiveReducedMotion(mode: ReducedMotionMode): Boolean {
    val context = LocalContext.current
    return remember(mode) {
        when (mode) {
            ReducedMotionMode.ON -> true
            ReducedMotionMode.OFF -> false
            ReducedMotionMode.SYSTEM -> {
                val scale = Settings.Global.getFloat(
                    context.contentResolver,
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1f
                )
                scale == 0f
            }
        }
    }
}

@Composable
fun ProvideReducedMotion(
    effectiveReducedMotion: Boolean,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalReducedMotion provides effectiveReducedMotion) {
        content()
    }
}
