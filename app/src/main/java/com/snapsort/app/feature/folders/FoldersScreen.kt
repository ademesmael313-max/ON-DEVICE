package com.snapsort.app.feature.folders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LocalActivity
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.snapsort.app.R
import com.snapsort.app.core.ui.components.EmptyState
import com.snapsort.app.core.ui.components.bottomBarHideNestedScroll
import com.snapsort.app.core.ui.components.FolderCard
import com.snapsort.app.core.ui.theme.CategoryColors
import com.snapsort.app.core.ui.theme.Spacing

/**
 * Folders screen: built-in category folders rendered with the
 * design-system [FolderCard] — each category keeps its distinct
 * color disc and icon, counts animate. Tapping a folder opens its
 * paged detail grid. Loading / error / empty states included.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoldersScreen(
    onOpenFolder: (Long) -> Unit = {},
    viewModel: FoldersViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.folders_title)) }
            )
        }
    ) { padding ->
        when {
            uiState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            uiState.hasError -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    EmptyState(
                        icon = Icons.Filled.ErrorOutline,
                        iconContentDescription = stringResource(R.string.folders_error_title),
                        title = stringResource(R.string.folders_error_title),
                        message = stringResource(R.string.common_error_generic)
                    )
                }
            }
            uiState.folders.isEmpty() -> {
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
            }
            else -> {
                LazyColumn(
                    modifier = Modifier
                        .bottomBarHideNestedScroll()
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
                            onClick = { onOpenFolder(folder.id) },
                            index = index,
                            modifier = Modifier.semantics {
                                contentDescription = context.getString(
                                    R.string.folder_open_description,
                                    folder.name
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

/** Category icon per stored folder icon name. Shared with Home. */
internal fun folderIcon(iconName: String): ImageVector = when (iconName) {
    "receipt" -> Icons.Filled.ReceiptLong
    "location" -> Icons.Filled.LocationOn
    "payments" -> Icons.Filled.Payments
    "note" -> Icons.Filled.StickyNote2
    "chat" -> Icons.Filled.Chat
    "ticket" -> Icons.Filled.LocalActivity
    "review" -> Icons.Filled.Warning
    else -> Icons.Filled.Folder
}

/** Category tint for a folder row, falling back to the palette. */
internal fun folderTint(iconName: String, id: Long): Color =
    CategoryColors.forIconName(iconName, fallbackIndex = id.toInt())
