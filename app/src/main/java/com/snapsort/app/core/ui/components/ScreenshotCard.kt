@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.snapsort.app.core.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.snapsort.app.core.ui.theme.SnapSortShapeTokens
import com.snapsort.app.core.ui.theme.pressScale
import com.snapsort.app.core.ui.theme.staggeredEntrance

/** Shared-element key for a screenshot thumbnail ↔ detail hero pair. */
fun screenshotSharedElementKey(screenshotId: Long): String = "screenshot-$screenshotId"

/**
 * Screenshot thumbnail card.
 *
 * Motion: press-to-scale + haptic tick (scale skipped under reduced
 * motion), staggered first-load entrance via [index]. All motion is
 * graphicsLayer-based, so scrolling and taps never block.
 *
 * Shared elements: when [sharedTransitionScope] and
 * [animatedVisibilityScope] are provided (Home/Search pass them from
 * the NavHost's `SharedTransitionLayout`), the card participates in
 * the thumbnail→detail transition under [sharedKey]. Both scopes
 * are null in previews/tests and the card simply renders statically.
 *
 * @param imageModel MediaStore URI string (or any Coil model); the
 * component stays domain-free — callers pass `Screenshot.contentUri`.
 */
@Composable
fun ScreenshotCard(
    imageModel: Any?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    index: Int = 0,
    sharedKey: String? = null,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    onLongClick: (() -> Unit)? = null,
    selected: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    val pressed by interactionSource.collectIsPressedAsState()

    LaunchedEffect(pressed) {
        if (pressed) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    var cardModifier = modifier
        .fillMaxWidth()
        .aspectRatio(1f)
        .clip(MaterialTheme.shapes.medium)
        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
        .staggeredEntrance(index)
        .pressScale(interactionSource, pressedScale = 0.95f)

    if (sharedKey != null && sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            cardModifier = cardModifier.sharedElement(
                sharedContentState = rememberSharedContentState(key = sharedKey),
                animatedVisibilityScope = animatedVisibilityScope
            )
        }
    }

    if (selected) {
        cardModifier = cardModifier.semantics { this.selected = true }
    }

    if (onClick != null && onLongClick != null) {
        cardModifier = cardModifier.combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            role = Role.Button,
            onClickLabel = contentDescription,
            onLongClickLabel = contentDescription,
            onClick = onClick,
            onLongClick = onLongClick
        )
    } else if (onClick != null) {
        cardModifier = cardModifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            role = Role.Button,
            onClickLabel = contentDescription,
            onClick = onClick
        )
    }

    Surface(
        modifier = cardModifier,
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = SnapSortShapeTokens.Medium
    ) {
        AsyncImage(
            model = imageModel,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}
