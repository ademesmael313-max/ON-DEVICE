package com.snapsort.app.core.ui.components

import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * One tab in [BottomBar]. Labels/descriptions are resolved by the
 * caller from string resources; navigation itself stays with the
 * caller via [onClick].
 */
data class BottomBarDestination(
    val label: String,
    val contentDescription: String,
    val icon: ImageVector,
    val selected: Boolean,
    val onClick: () -> Unit
)

/** Material 3 bottom navigation bar built from [destinations]. */
@Composable
fun BottomBar(destinations: List<BottomBarDestination>) {
    NavigationBar {
        destinations.forEach { destination ->
            NavigationBarItem(
                selected = destination.selected,
                onClick = destination.onClick,
                icon = {
                    Icon(
                        imageVector = destination.icon,
                        contentDescription = destination.contentDescription
                    )
                },
                label = { Text(text = destination.label) }
            )
        }
    }
}
