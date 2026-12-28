package com.snapsort.app.core.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.snapsort.app.domain.model.ReducedMotionMode
import kotlinx.coroutines.delay

/**
 * Reduced-motion support. Screens read [LocalReducedMotion] and swap
 * movement for simple fades when it is true. The effective value is
 * resolved from the user's setting plus the system animator scale
 * (Settings.Global.ANIMATOR_DURATION_SCALE == 0 means the system has
 * animations turned off).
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

/**
 * Press-to-scale feedback via [graphicsLayer] (no recomposition
 * during the animation, input never blocked). With reduced motion
 * the scale is skipped entirely.
 */
@Composable
fun Modifier.pressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.96f
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val reducedMotion = isReducedMotion
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) pressedScale else 1f,
        animationSpec = MotionSprings.snappy(),
        label = "pressScale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Staggered first-load entrance: fades and rises a short distance,
 * delayed by [index] ([MotionDurations.StaggerStepMillis] per item,
 * capped at [MotionDurations.StaggerMaxItems] so long lists never
 * lag). With reduced motion only a quick fade plays. Presentation
 * only — driven through [graphicsLayer], so it never blocks input.
 */
@Composable
fun Modifier.staggeredEntrance(index: Int): Modifier {
    val reducedMotion = isReducedMotion
    val progress = remember { Animatable(0f) }
    LaunchedEffect(index) {
        val cappedIndex = index.coerceIn(0, MotionDurations.StaggerMaxItems)
        if (cappedIndex > 0) delay(cappedIndex * MotionDurations.StaggerStepMillis.toLong())
        if (reducedMotion) {
            progress.animateTo(1f, animationSpec = MotionTweens.fade())
        } else {
            progress.animateTo(1f, animationSpec = MotionSprings.gentle<Float>())
        }
    }
    return this.graphicsLayer {
        val value = progress.value
        alpha = value
        translationY = if (reducedMotion) 0f else (1f - value) * 24.dp.toPx()
    }
}
