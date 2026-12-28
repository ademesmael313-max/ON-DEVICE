package com.snapsort.app.core.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import com.snapsort.app.core.ui.theme.MotionDurations
import com.snapsort.app.core.ui.theme.SnapSortShapeTokens
import com.snapsort.app.core.ui.theme.isReducedMotion

/**
 * Shimmering placeholder block for loading states. The sweep is
 * driven by an infinite transition and read in the draw phase, so
 * the parent does not recompose per frame. With reduced motion it
 * renders as a static tonal block.
 */
@Composable
fun ShimmerPlaceholder(
    modifier: Modifier = Modifier,
    shape: Shape = SnapSortShapeTokens.Large
) {
    val reducedMotion = isReducedMotion
    val baseColor = MaterialTheme.colorScheme.surfaceVariant
    val highlightColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)

    if (reducedMotion) {
        Box(
            modifier = modifier
                .clip(shape)
                .background(baseColor)
        )
        return
    }

    val transition = rememberInfiniteTransition(label = "shimmer")
    val sweep by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = MotionDurations.Shimmer,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerSweep"
    )

    Box(
        modifier = modifier
            .clip(shape)
            .background(baseColor)
            .background(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        baseColor,
                        highlightColor,
                        baseColor
                    ),
                    startX = -300f + sweep * 900f,
                    endX = 300f + sweep * 900f
                )
            )
    )
}
