package com.snapsort.app.core.ui.components

import androidx.compose.animation.animateDpAsOffset
import androidx.compose.animation.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToPx
import com.snapsort.app.R

/**
 * One tab in the floating bar. Labels/descriptions are resolved by
 * the caller from string resources; navigation itself stays with
 * the caller via [onClick].
 */
data class BottomBarDestination(
    val label: String,
    val contentDescription: String,
    val icon: ImageVector,
    val selected: Boolean,
    val onClick: () -> Unit
)

/** Height of the floating pill plus its bottom margin (content clears the pill by this much, plus the navigation-bar inset, which callers add). */
val FloatingBarBottomMargin = 16.dp
val FloatingBarHeight = 64.dp
val FloatingBarReservedHeight: Dp = FloatingBarHeight + FloatingBarBottomMargin + 4.dp

/** Receives scroll-driven bar visibility (true = show) from tab screens; see [bottomBarHideNestedScroll]. */
val LocalBottomBarVisibility = compositionLocalOf<((Boolean) -> Unit)?> { null }

/**
 * Wires this scrollable to the hide-on-scroll bar: scrolling down
 * hides the pill, scrolling up brings it back (with a small
 * threshold so bar state doesn't flicker per pixel). No-op when no
 * [LocalBottomBarVisibility] handler is provided (previews/tests).
 */
@Composable
fun Modifier.bottomBarHideNestedScroll(): Modifier {
    val onVisibilityChange = LocalBottomBarVisibility.current ?: return this
    val connection = remember(onVisibilityChange) {
        object : NestedScrollConnection {
            private var accumulatedDy = 0f

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                accumulatedDy += consumed.y
                if (accumulatedDy < -HIDE_THRESHOLD_PX) {
                    onVisibilityChange(false)
                    accumulatedDy = 0f
                } else if (accumulatedDy > HIDE_THRESHOLD_PX) {
                    onVisibilityChange(true)
                    accumulatedDy = 0f
                }
                return Offset.Zero
            }
        }
    }
    return this.nestedScroll(connection)
}

private const val HIDE_THRESHOLD_PX = 64f

/**
 * Floating pill bottom bar: a fully-rounded surface floating above
 * the content with a sliding "morphing" indicator behind the
 * selected tab. [visible] slides/fades the pill out (scroll-down
 * hide); the layout footprint stays reserved by the caller via
 * [FloatingBarReservedHeight], so content never jumps.
 */
@Composable
fun FloatingBottomBar(
    destinations: List<BottomBarDestination>,
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = spring(),
        label = "floatingBarVisibility"
    )
    if (!visible && progress == 0f) return

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = FloatingBarBottomMargin),
        contentAlignment = Alignment.BottomCenter
    ) {
        val pillWidth = minOf(maxWidth, 480.dp)
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceContainer,
            shadowElevation = 6.dp,
            tonalElevation = 3.dp,
            modifier = Modifier
                .width(pillWidth)
                .height(FloatingBarHeight)
                .graphicsLayer {
                    alpha = progress
                    translationY = (1f - progress) * 96.dp.toPx()
                }
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                val selectedIndex =
                    destinations.indexOfFirst { it.selected }.coerceAtLeast(0)
                val itemWidth = pillWidth / destinations.size
                val indicatorOffset by animateDpAsOffset(
                    targetValue = itemWidth * selectedIndex,
                    animationSpec = spring(),
                    label = "tabIndicatorOffset"
                )
                // Morphing indicator: slides (springs) to the selected tab.
                Box(
                    modifier = Modifier
                        .offset { IntOffset(indicatorOffset.roundToPx(), 0) }
                        .width(itemWidth)
                        .fillMaxHeight()
                        .padding(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxSize()
                    ) {}
                }
                Row(modifier = Modifier.fillMaxSize()) {
                    destinations.forEach { destination ->
                        val iconScale by animateFloatAsState(
                            targetValue = if (destination.selected) 1.15f else 1f,
                            animationSpec = spring(),
                            label = "tabIconScale"
                        )
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .selectable(
                                    selected = destination.selected,
                                    role = Role.Tab,
                                    onClick = destination.onClick
                                )
                        ) {
                            Icon(
                                imageVector = destination.icon,
                                contentDescription = destination.contentDescription,
                                tint = if (destination.selected) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.graphicsLayer {
                                    val s = iconScale
                                    scaleX = s
                                    scaleY = s
                                }
                            )
                            Text(
                                text = destination.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (destination.selected) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Selection-mode morph of the floating bar: same pill footprint,
 * inverse-surface styling, with close + count on the left and the
 * batch actions (favorite/share/archive/delete) on the right.
 * Callers animate entry/exit (AnimatedVisibility).
 */
@Composable
fun FloatingSelectionToolbar(
    count: Int,
    onClose: () -> Unit,
    onFavorite: () -> Unit,
    onShare: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = FloatingBarBottomMargin),
        contentAlignment = Alignment.BottomCenter
    ) {
        val pillWidth = minOf(maxWidth, 480.dp)
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            shadowElevation = 6.dp,
            tonalElevation = 3.dp,
            modifier = Modifier
                .width(pillWidth)
                .height(FloatingBarHeight)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp)
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.folder_clear_selection)
                    )
                }
                Text(
                    text = stringResource(R.string.folder_selected_count, count),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onFavorite) {
                    Icon(
                        imageVector = Icons.Filled.Favorite,
                        contentDescription = stringResource(R.string.folder_action_favorite)
                    )
                }
                IconButton(onClick = onShare) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = stringResource(R.string.folder_action_share)
                    )
                }
                IconButton(onClick = onArchive) {
                    Icon(
                        imageVector = Icons.Filled.Archive,
                        contentDescription = stringResource(R.string.folder_action_archive)
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.folder_action_delete)
                    )
                }
            }
        }
    }
}

/** Preview/gallery form of the floating bar (always visible). */
@Composable
fun BottomBar(destinations: List<BottomBarDestination>) {
    FloatingBottomBar(destinations = destinations, visible = true)
}
