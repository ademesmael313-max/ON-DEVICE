package com.snapsort.app.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import com.snapsort.app.core.ui.theme.Spacing
import com.snapsort.app.core.ui.theme.SnapSortElevation
import com.snapsort.app.core.ui.theme.pressScale
import com.snapsort.app.core.ui.theme.staggeredEntrance

/**
 * Folder row card: category color disc with its icon, folder name,
 * and an animated screenshot counter with a caller-supplied suffix
 * (e.g. "screenshots" from string resources). Large rounded corners
 * and generous padding per the design system. [onClick] null renders
 * a passive card; otherwise press-to-scale feedback applies.
 */
@Composable
fun FolderCard(
    name: String,
    screenshotCount: Int,
    countSuffix: String,
    color: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    index: Int = 0
) {
    val interactionSource = remember { MutableInteractionSource() }
    var cardModifier = modifier
        .fillMaxWidth()
        .sizeIn(minHeight = Spacing.Xl + Spacing.Xl)
        .staggeredEntrance(index)
        .pressScale(interactionSource, pressedScale = 0.98f)
    if (onClick != null) {
        cardModifier = cardModifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            role = Role.Button,
            onClick = onClick
        )
    }

    Card(
        modifier = cardModifier,
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = SnapSortElevation.Low),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier.padding(Spacing.Lg),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(Spacing.Xl + Spacing.Lg)
                    .background(color = color, shape = CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White
                )
            }
            Spacer(modifier = Modifier.width(Spacing.Lg))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Xs)
                ) {
                    AnimatedCounter(
                        value = screenshotCount,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                    )
                    Text(
                        text = countSuffix,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
