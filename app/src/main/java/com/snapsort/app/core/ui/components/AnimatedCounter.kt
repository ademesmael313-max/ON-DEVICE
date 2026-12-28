package com.snapsort.app.core.ui.components

import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.snap
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import com.snapsort.app.core.ui.theme.MotionSprings
import com.snapsort.app.core.ui.theme.isReducedMotion
import java.text.NumberFormat

/**
 * Animated integer counter. Rolls to [value] with the gentle spring;
 * with reduced motion it snaps instantly. Locale-grouped digits.
 */
@Composable
fun AnimatedCounter(
    value: Int,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium
) {
    val reducedMotion = isReducedMotion
    val animatedValue by animateIntAsState(
        targetValue = value,
        animationSpec = if (reducedMotion) snap() else MotionSprings.gentle(),
        label = "animatedCounter"
    )
    Text(
        text = NumberFormat.getInstance().format(animatedValue),
        style = style,
        modifier = modifier
    )
}
