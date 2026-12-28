package com.snapsort.app.feature.folders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.snapsort.app.R
import com.snapsort.app.core.ui.components.EmptyState
import com.snapsort.app.core.ui.components.FolderCard
import com.snapsort.app.core.ui.theme.CategoryColors
import com.snapsort.app.core.ui.theme.Spacing

/**
 * Folders screen: built-in category folders rendered with the
 * design-system [FolderCard] — each category keeps its distinct
 * color disc and icon, counts animate. User folders join this list
 * in a later phase.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoldersScreen(
    viewModel: FoldersViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.folders_title)) }
            )
        }
    ) { padding ->
        if (uiState.folders.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                EmptyState(
                    icon = Icons.Filled.Folder,
                    iconContentDescription = stringResource(R.string.folders_empty_title),
                    title = stringResource(R.string.folders_empty_title),
                    message = stringResource(R.string.folders_empty_message)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(Spacing.Screen),
                verticalArrangement = Arrangement.spacedBy(Spacing.Sm)
            ) {
                itemsIndexed(
                    items = uiState.folders,
                    key = { _, folder -> folder.id }
                ) { index, folder ->
                    FolderCard(
                        name = folder.name,
                        screenshotCount = folder.screenshotCount,
                        countSuffix = stringResource(R.string.folders_screenshots_suffix),
                        color = folderTint(folder.iconName, folder.id),
                        icon = folderIcon(folder.iconName),
                        index = index
                    )
                }
            }
        }
    }
}

/** Category icon per stored folder icon name. */
private fun folderIcon(iconName: String): ImageVector = when (iconName) {
    "receipt" -> Icons.Filled.ReceiptLong
    "location" -> Icons.Filled.LocationOn
    "payments" -> Icons.Filled.Payments
    "note" -> Icons.Filled.StickyNote2
    else -> Icons.Filled.Folder
}

/** Category tint for a folder row, falling back to the palette. */
private fun folderTint(iconName: String, id: Long): Color =
    CategoryColors.forIconName(iconName, fallbackIndex = id.toInt())
