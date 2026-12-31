@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package com.snapsort.app.feature.folderdetail

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import com.snapsort.app.R
import com.snapsort.app.core.common.MediaAccessState
import com.snapsort.app.core.common.MediaPermission
import com.snapsort.app.core.ui.components.EmptyState
import com.snapsort.app.core.ui.components.MediaAccessBanner
import com.snapsort.app.core.ui.components.ScreenshotCard
import com.snapsort.app.core.ui.components.rememberMediaAccessState
import com.snapsort.app.core.ui.components.screenshotSharedElementKey
import com.snapsort.app.core.ui.theme.Spacing
import com.snapsort.app.domain.model.Screenshot
import com.snapsort.app.domain.model.ScreenshotSort
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** One sticky-headed day section of the folder grid. */
private data class DaySection(
    val dayKey: String,
    val label: String,
    val items: List<Screenshot>
)

/**
 * Folder detail: paged grid grouped under sticky date headers,
 * sort + filter chips, and long-press multi-select with an
 * animated action bar (favorite / share / archive / remove).
 *
 * The grid is a [LazyColumn] of chunked rows (column count from
 * available width) so date headers can stick; only loaded pages
 * are composed, and appends trigger as the last loaded item is
 * approached — scrolling stays smooth at 5,000+ items. Selection
 * and paging live in the ViewModel, so rotation keeps both.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun FolderDetailScreen(
    onBack: () -> Unit,
    onOpenDetail: (Long, List<Long>) -> Unit,
    onOpenPaywall: () -> Unit,
    sharedTransitionScope: androidx.compose.animation.SharedTransitionScope? = null,
    animatedVisibilityScope: androidx.compose.animation.AnimatedVisibilityScope? = null,
    viewModel: FolderDetailViewModel = hiltViewModel()
) {
    val folder by viewModel.folder.collectAsStateWithLifecycle()
    val sort by viewModel.sort.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val selectedIds by viewModel.selectedIds.collectAsStateWithLifecycle()
    val isPro by viewModel.isPro.collectAsStateWithLifecycle()
    val isExporting by viewModel.isExporting.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val requestedBefore by viewModel.mediaPermissionRequested.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val exportShareTitle = stringResource(R.string.export_share_title)
    val exportFailedMessage = stringResource(R.string.export_failed)
    var requestedThisSession by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var exportWithText by remember { mutableStateOf(true) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        requestedThisSession = true
        viewModel.markMediaPermissionRequested()
    }
    val accessState = rememberMediaAccessState(
        hasRequestedBefore = requestedBefore || requestedThisSession
    )

    val pagingItems = viewModel.paging.collectAsLazyPagingItems()
    val snapshotItems = pagingItems.itemSnapshotList.items
    val selecting = selectedIds.isNotEmpty()
    val listState = rememberLazyListState()

    // Touching the last loaded item lets Paging prefetch the next page.
    LaunchedEffect(snapshotItems.size) {
        if (snapshotItems.isNotEmpty()) {
            pagingItems[snapshotItems.lastIndex]
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.exportEvents.collect { event ->
            when (event) {
                is FolderExportEvent.Ready -> {
                    val uri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        event.file
                    )
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(
                        Intent.createChooser(
                            intent,
                            exportShareTitle
                        )
                    )
                }
                FolderExportEvent.Failed -> {
                    snackbarHostState.showSnackbar(
                        message = exportFailedMessage
                    )
                }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (selecting) {
                            stringResource(R.string.folder_selected_count, selectedIds.size)
                        } else {
                            folder?.name ?: stringResource(R.string.folders_title)
                        }
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = { if (selecting) viewModel.clearSelection() else onBack() },
                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Icon(
                            imageVector = if (selecting) {
                                Icons.Filled.Close
                            } else {
                                Icons.AutoMirrored.Filled.ArrowBack
                            },
                            contentDescription = if (selecting) {
                                stringResource(R.string.folder_clear_selection)
                            } else {
                                stringResource(R.string.common_back)
                            }
                        )
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (accessState != MediaAccessState.FULL) {
                    MediaAccessBanner(
                        accessState = accessState,
                        hasRequestedBefore = requestedBefore || requestedThisSession,
                        onGrant = {
                            requestedThisSession = true
                            permissionLauncher.launch(MediaPermission.permissionsToRequest())
                        },
                        onOpenSettings = {
                            val intent = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null)
                            )
                            context.startActivity(intent)
                        }
                    )
                }

                SortFilterRow(
                    sort = sort,
                    filter = filter,
                    onSortChange = viewModel::setSort,
                    onFilterChange = viewModel::setFilter
                )

                val refreshState = pagingItems.loadState.refresh
                when {
                    refreshState is LoadState.Loading && snapshotItems.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    refreshState is LoadState.Error && snapshotItems.isEmpty() -> {
                        EmptyState(
                            icon = Icons.Filled.ErrorOutline,
                            iconContentDescription = stringResource(R.string.folder_error_title),
                            title = stringResource(R.string.folder_error_title),
                            message = stringResource(R.string.common_error_generic),
                            actionLabel = stringResource(R.string.common_retry),
                            onAction = { pagingItems.retry() }
                        )
                    }
                    snapshotItems.isEmpty() -> {
                        EmptyState(
                            icon = Icons.Filled.Folder,
                            iconContentDescription = stringResource(R.string.folder_detail_empty_title),
                            title = stringResource(R.string.folder_detail_empty_title),
                            message = stringResource(
                                if (filter == FolderItemFilter.ALL) {
                                    R.string.folder_detail_empty_message
                                } else {
                                    R.string.folder_detail_empty_filtered_message
                                }
                            ),
                            actionLabel = if (filter == FolderItemFilter.ALL) {
                                null
                            } else {
                                stringResource(R.string.folder_filter_all)
                            },
                            onAction = if (filter == FolderItemFilter.ALL) {
                                null
                            } else {
                                { viewModel.setFilter(FolderItemFilter.ALL) }
                            }
                        )
                    }
                    else -> {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val columnCount = (maxWidth / 120.dp).toInt().coerceIn(2, 6)
                            val dayKeyFormat = remember { SimpleDateFormat("yyyyMMdd", Locale.US) }
                            val dayLabelFormat = remember {
                                SimpleDateFormat("EEEE, MMM d, yyyy", Locale.getDefault())
                            }
                            val descriptionFormat = remember {
                                SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
                            }
                            val sections = remember(snapshotItems) {
                                groupConsecutiveByDay(snapshotItems, dayKeyFormat, dayLabelFormat)
                            }
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(Spacing.Screen),
                                verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                sections.forEachIndexed { sectionIndex, section ->
                                    stickyHeader(key = "header-${section.dayKey}-$sectionIndex") {
                                        Surface(
                                            color = MaterialTheme.colorScheme.background,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = section.label,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(vertical = Spacing.Xs)
                                            )
                                        }
                                    }
                                    items(
                                        items = section.items.chunked(columnCount),
                                        key = { row -> "row-${row.first().id}" }
                                    ) { row ->
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            row.forEach { screenshot ->
                                                val isSelected = screenshot.id in selectedIds
                                                val itemIndex = remember(screenshot.id, snapshotItems.size) {
                                                    snapshotItems.indexOfFirst { it.id == screenshot.id }
                                                        .coerceAtLeast(0)
                                                }
                                                Box(modifier = Modifier.weight(1f)) {
                                                    ScreenshotCard(
                                                        imageModel = screenshot.contentUri,
                                                        contentDescription = if (selecting) {
                                                            stringResource(R.string.folder_select_screenshot)
                                                        } else {
                                                            stringResource(
                                                                R.string.home_screenshot_description,
                                                                descriptionFormat.format(
                                                                    Date(screenshot.dateTakenMillis)
                                                                )
                                                            )
                                                        },
                                                        onClick = {
                                                            if (selecting) {
                                                                viewModel.toggleSelection(screenshot.id)
                                                            } else {
                                                                onOpenDetail(
                                                                    screenshot.id,
                                                                    snapshotItems.map { it.id }
                                                                )
                                                            }
                                                        },
                                                        onLongClick = {
                                                            viewModel.startSelection(screenshot.id)
                                                        },
                                                        selected = isSelected,
                                                        index = itemIndex,
                                                        sharedKey = screenshotSharedElementKey(screenshot.id),
                                                        sharedTransitionScope = sharedTransitionScope,
                                                        animatedVisibilityScope = animatedVisibilityScope
                                                    )
                                                    if (isSelected) {
                                                        Surface(
                                                            shape = CircleShape,
                                                            color = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier
                                                                .align(Alignment.TopStart)
                                                                .padding(Spacing.Xs)
                                                                .size(24.dp)
                                                        ) {
                                                            Box(contentAlignment = Alignment.Center) {
                                                                Icon(
                                                                    imageVector = Icons.Filled.Check,
                                                                    contentDescription = null,
                                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                                    modifier = Modifier.size(16.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            repeat(columnCount - row.size) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }

                                val appendState = pagingItems.loadState.append
                                if (appendState is LoadState.Loading) {
                                    item(key = "append-loading") {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(72.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CircularProgressIndicator()
                                        }
                                    }
                                } else if (appendState is LoadState.Error) {
                                    item(key = "append-error") {
                                        Box(
                                            modifier = Modifier.fillMaxWidth(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            TextButton(
                                                onClick = { pagingItems.retry() },
                                                modifier = Modifier.sizeIn(
                                                    minWidth = 48.dp,
                                                    minHeight = 48.dp
                                                )
                                            ) {
                                                Text(text = stringResource(R.string.common_retry))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Animated multi-select action bar.
            AnimatedVisibility(
                visible = selecting,
                enter = fadeIn() + slideInVertically { it },
                exit = fadeOut() + slideOutVertically { it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(Spacing.Screen)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    tonalElevation = Spacing.Sm,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = Spacing.Xs)
                    ) {
                        SelectionAction(
                            icon = Icons.Filled.Favorite,
                            label = stringResource(R.string.folder_action_favorite),
                            onClick = viewModel::toggleFavoriteSelected
                        )
                        val shareChooserTitle = stringResource(R.string.folder_action_share)
                        SelectionAction(
                            icon = Icons.Filled.Share,
                            label = shareChooserTitle,
                            onClick = {
                                shareScreenshots(
                                    context = context,
                                    chooserTitle = shareChooserTitle,
                                    uris = snapshotItems
                                        .filter { it.id in selectedIds }
                                        .map { Uri.parse(it.contentUri) }
                                )
                            }
                        )
                        SelectionAction(
                            icon = Icons.Filled.PictureAsPdf,
                            label = stringResource(R.string.folder_action_pdf),
                            onClick = {
                                if (isPro) {
                                    showExportDialog = true
                                } else {
                                    onOpenPaywall()
                                }
                            }
                        )
                        SelectionAction(
                            icon = Icons.Filled.Archive,
                            label = stringResource(R.string.folder_action_archive),
                            onClick = viewModel::archiveSelected
                        )
                        SelectionAction(
                            icon = Icons.Filled.Delete,
                            label = stringResource(R.string.folder_action_delete),
                            onClick = { showDeleteConfirm = true }
                        )
                    }
                }
            }
        }
    }

    if (isExporting) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(text = stringResource(R.string.export_working_title)) },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.width(Spacing.Md))
                    Text(text = stringResource(R.string.export_working_message))
                }
            },
            confirmButton = {}
        )
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text(text = stringResource(R.string.export_title)) },
            text = {
                Column {
                    Text(
                        text = stringResource(
                            R.string.export_message,
                            selectedIds.size
                        )
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.export_include_text),
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = exportWithText,
                            onCheckedChange = { exportWithText = it }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showExportDialog = false
                        viewModel.exportSelected(exportWithText)
                    },
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text(text = stringResource(R.string.export_action))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showExportDialog = false },
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text(text = stringResource(R.string.common_cancel))
                }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(text = stringResource(R.string.folder_delete_confirm_title)) },
            text = {
                Text(
                    text = stringResource(
                        R.string.folder_delete_confirm_message,
                        selectedIds.size
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteSelected()
                    },
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text(text = stringResource(R.string.folder_action_delete))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteConfirm = false },
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text(text = stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

@Composable
private fun SortFilterRow(
    sort: ScreenshotSort,
    filter: FolderItemFilter,
    onSortChange: (ScreenshotSort) -> Unit,
    onFilterChange: (FolderItemFilter) -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Spacing.Screen, vertical = Spacing.Sm)
    ) {
        SortChip(
            label = stringResource(R.string.folder_sort_newest),
            selected = sort == ScreenshotSort.NEWEST_FIRST,
            onClick = { onSortChange(ScreenshotSort.NEWEST_FIRST) }
        )
        SortChip(
            label = stringResource(R.string.folder_sort_oldest),
            selected = sort == ScreenshotSort.OLDEST_FIRST,
            onClick = { onSortChange(ScreenshotSort.OLDEST_FIRST) }
        )
        SortChip(
            label = stringResource(R.string.folder_sort_name),
            selected = sort == ScreenshotSort.NAME,
            onClick = { onSortChange(ScreenshotSort.NAME) }
        )
        SortChip(
            label = stringResource(R.string.folder_sort_size),
            selected = sort == ScreenshotSort.SIZE_LARGEST_FIRST,
            onClick = { onSortChange(ScreenshotSort.SIZE_LARGEST_FIRST) }
        )
        SortChip(
            label = stringResource(R.string.folder_filter_all),
            selected = filter == FolderItemFilter.ALL,
            onClick = { onFilterChange(FolderItemFilter.ALL) }
        )
        SortChip(
            label = stringResource(R.string.folder_filter_favorites),
            selected = filter == FolderItemFilter.FAVORITES,
            onClick = { onFilterChange(FolderItemFilter.FAVORITES) }
        )
        SortChip(
            label = stringResource(R.string.folder_filter_with_text),
            selected = filter == FolderItemFilter.WITH_TEXT,
            onClick = { onFilterChange(FolderItemFilter.WITH_TEXT) }
        )
    }
}

@Composable
private fun SortChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text = label) }
    )
}


@Composable
private fun SelectionAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .sizeIn(minWidth = 64.dp, minHeight = 48.dp)
            .padding(horizontal = Spacing.Xs, vertical = Spacing.Sm)
    ) {
        Icon(imageVector = icon, contentDescription = label)
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(top = Spacing.Xs)
        )
    }
}

private fun shareScreenshots(context: android.content.Context, chooserTitle: String, uris: List<Uri>) {
    if (uris.isEmpty()) return
    val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
        type = "image/*"
        putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching {
        context.startActivity(
            Intent.createChooser(intent, chooserTitle)
        )
    }
}

/** Groups consecutive items sharing a calendar day (paging order preserved). */
private fun groupConsecutiveByDay(
    items: List<Screenshot>,
    dayKeyFormat: SimpleDateFormat,
    dayLabelFormat: SimpleDateFormat
): List<DaySection> {
    val sections = mutableListOf<DaySection>()
    for (item in items) {
        val date = Date(item.dateTakenMillis)
        val key = dayKeyFormat.format(date)
        val last = sections.lastOrNull()
        if (last != null && last.dayKey == key) {
            sections[sections.lastIndex] = last.copy(items = last.items + item)
        } else {
            sections += DaySection(
                dayKey = key,
                label = dayLabelFormat.format(date),
                items = listOf(item)
            )
        }
    }
    return sections
}
