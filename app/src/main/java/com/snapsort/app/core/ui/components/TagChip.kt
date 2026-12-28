package com.snapsort.app.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.snapsort.app.core.ui.theme.Spacing
import com.snapsort.app.core.ui.theme.pressScale

/**
 * Tag pill: colored dot + label. Selected tags fill with the
 * primary container; unselected stay on the surface variant.
 * Interactive chips keep a 48dp touch target (the visual pill is
 * smaller and centered inside it) and get press-to-scale feedback.
 */
@Composable
fun TagChip(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    var chipModifier = modifier
        .heightIn(min = if (onClick != null) 48.dp else 0.dp)
        .pressScale(interactionSource, pressedScale = 0.94f)
    if (onClick != null) {
        chipModifier = chipModifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            role = Role.Button,
            onClick = onClick
        )
    }

    Box(
        modifier = chipModifier.sizeIn(minHeight = 48.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = containerColor,
            shape = CircleShape
        ) {
            Row(
                modifier = Modifier.padding(
                    horizontal = Spacing.Lg,
                    vertical = Spacing.Sm
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(color = color, shape = CircleShape)
                )
                Spacer(modifier = Modifier.width(Spacing.Sm))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor
                )
            }
        }
    }
}
