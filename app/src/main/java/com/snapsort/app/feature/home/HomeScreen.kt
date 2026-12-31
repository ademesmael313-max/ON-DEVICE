@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package com.snapsort.app.feature.home
import android.Manifest

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import com.snapsort.app.R
import com.snapsort.app.core.common.MediaAccessState
import com.snapsort.app.core.common.MediaPermission
import com.snapsort.app.core.common.NotificationPermission
import com.snapsort.app.core.ui.components.AnimatedCounter
import com.snapsort.app.core.ui.components.EmptyState
import com.snapsort.app.core.ui.components.FolderCard
import com.snapsort.app.core.ui.components.MediaAccessBanner
import com.snapsort.app.core.ui.components.PrimaryButton
import com.snapsort.app.core.ui.components.ScanProgressRing
import com.snapsort.app.core.ui.components.ScreenshotCard
import com.snapsort.app.core.ui.components.rememberMediaAccessState
import com.snapsort.app.core.ui.components.screenshotSharedElementKey
import com.snapsort.app.core.ui.theme.SnapSortElevation
import com.snapsort.app.core.ui.theme.Spacing
import com.snapsort.app.domain.model.Folder
import com.snapsort.app.domain.model.ScanProgress
import com.snapsort.app.domain.model.ScanState
import com.snapsort.app.feature.folders.folderIcon
import com.snapsort.app.feature.folders.folderTint
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Home: greeting, permission banner (when needed), scan-progress
 * card, category cards with animated counts, and a **paged**
 * Recent grid. The grid is a single [LazyVerticalGrid] whose
 * header sections span all columns; grid state is saveable, so
 * rotation keeps the scroll position. Loading / empty / error /
 * partial-permission states are all handled inline.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenSearch: () -> Unit,
    onOpenDetail: (Long, List<Long>) -> Unit,
    onOpenFolder: (Long) -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val totalCount by viewModel.totalCount.collectAsStateWithLifecycle()
    val scanProgress by viewModel.scanProgress.collectAsStateWithLifecycle()
    val requestedBefore by viewModel.mediaPermissionRequested.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var requestedThisSession by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        requestedThisSession = true
        viewModel.markMediaPermissionRequested()
    }

    val accessState = rememberMediaAccessState(
        hasRequestedBefore = requestedBefore || requestedThisSession
    )
    val hasAccess = accessState == MediaAccessState.FULL ||
        accessState == MediaAccessState.PARTIAL

    // Granting access mid-session (banner dialog, or returning from
    // system Settings) must start a scan right away: neither the
    // permission callback nor the resume-state refresh enqueues
    // one, and the periodic job can be ~30 min away. Fire only on
    // the false -> true transition; the already-granted entry case
    // is covered by MainActivity's app-open check.
    var previousHasAccess by remember { mutableStateOf(hasAccess) }
    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Declining only hides scan progress notifications. */ }
    LaunchedEffect(hasAccess) {
        if (hasAccess && !previousHasAccess) {
            viewModel.scanNow()
            if (NotificationPermission.shouldRequest(context)) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        previousHasAccess = hasAccess
    }

    val pagingItems = viewModel.recentPaging.collectAsLazyPagingItems()
    val gridState = rememberLazyGridState()
    val refreshState = pagingItems.loadState.refresh

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.home_title)) },
                actions = {
                    IconButton(
                        onClick = onOpenSearch,
                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = stringResource(R.string.nav_search_content_description)
                        )
                    }
                }
            )
        }
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 120.dp),
            state = gridState,
            contentPadding = PaddingValues(bottom = Spacing.Screen),
            verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Greeting header.
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(
                    modifier = Modifier.padding(
                        horizontal = Spacing.Screen,
                        vertical = Spacing.Sm
                    )
                ) {
                    Text(
                        text = stringResource(greetingStringRes()),
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Spacer(modifier = Modifier.height(Spacing.Xs))
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
                        AnimatedCounter(
                            value = totalCount,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = stringResource(R.string.home_screenshots_suffix),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (accessState != MediaAccessState.FULL) {
                item(span = { GridItemSpan(maxLineSpan) }) {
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
            }

            if (hasAccess) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    ScanCard(
                        progress = scanProgress,
                        onScanNow = viewModel::scanNow
                    )
                }
            }

            if (folders.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = stringResource(R.string.home_categories_title),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(
                            horizontal = Spacing.Screen,
                            vertical = Spacing.Xs
                        )
                    )
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = Spacing.Screen),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)
                    ) {
                        items(
                            items = folders,
                            key = { folder: Folder -> folder.id }
                        ) { folder ->
                            FolderCard(
                                name = folder.name,
                                screenshotCount = folder.screenshotCount,
                                countSuffix = stringResource(R.string.folders_screenshots_suffix),
                                color = folderTint(folder.iconName, folder.id),
                                icon = folderIcon(folder.iconName),
                                onClick = { onOpenFolder(folder.id) },
                                modifier = Modifier.width(260.dp)
                            )
                        }
                    }
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = stringResource(R.string.home_recent_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(
                        horizontal = Spacing.Screen,
                        vertical = Spacing.Xs
                    )
                )
            }

            when {
                refreshState is LoadState.Loading && pagingItems.itemCount == 0 -> {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 220.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val loadingDescription = stringResource(R.string.home_loading)
                            CircularProgressIndicator(
                                modifier = Modifier.semantics {
                                    contentDescription = loadingDescription
                                }
                            )
                        }
                    }
                }
                refreshState is LoadState.Error && pagingItems.itemCount == 0 -> {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyState(
                            icon = Icons.Filled.ErrorOutline,
                            iconContentDescription = stringResource(R.string.home_error_title),
                            title = stringResource(R.string.home_error_title),
                            message = stringResource(R.string.common_error_generic),
                            actionLabel = stringResource(R.string.common_retry),
                            onAction = { pagingItems.retry() }
                        )
                    }
                }
                refreshState is LoadState.NotLoading && pagingItems.itemCount == 0 -> {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyState(
                            icon = Icons.Filled.Image,
                            iconContentDescription = stringResource(R.string.home_empty_title),
                            title = stringResource(R.string.home_empty_title),
                            message = stringResource(R.string.home_empty_message),
                            actionLabel = if (hasAccess) {
                                stringResource(R.string.home_scan_button)
                            } else {
                                null
                            },
                            onAction = if (hasAccess) viewModel::scanNow else null
                        )
                    }
                }
                else -> {
                    items(
                        count = pagingItems.itemCount,
                        key = { index -> pagingItems.peek(index)?.id ?: index }
                    ) { index ->
                        val screenshot = pagingItems[index]
                        if (screenshot != null) {
                            val dateLabel = rememberScreenshotDateLabel(screenshot.dateTakenMillis)
                            ScreenshotCard(
                                imageModel = screenshot.contentUri,
                                contentDescription = stringResource(
                                    R.string.home_screenshot_description,
                                    dateLabel
                                ),
                                onClick = {
                                    onOpenDetail(
                                        screenshot.id,
                                        pagingItems.itemSnapshotList.items.map { it.id }
                                    )
                                },
                                index = index,
                                sharedKey = screenshotSharedElementKey(screenshot.id),
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animatedVisibilityScope
                            )
                        }
                    }
                }
            }

            val appendState = pagingItems.loadState.append
            if (appendState is LoadState.Loading) {
                item(span = { GridItemSpan(maxLineSpan) }) {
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
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        TextButton(
                            onClick = { pagingItems.retry() },
                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Text(text = stringResource(R.string.common_retry))
                        }
                    }
                }
            }
        }
    }
}

private fun greetingStringRes(): Int {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when {
        hour < 12 -> R.string.home_greeting_morning
        hour < 18 -> R.string.home_greeting_afternoon
        else -> R.string.home_greeting_evening
    }
}

@Composable
private fun ScanCard(
    progress: ScanProgress,
    onScanNow: () -> Unit
) {
    val isScanning = progress.state == ScanState.SCANNING ||
        progress.state == ScanState.PROCESSING
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.Screen, vertical = Spacing.Sm),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = SnapSortElevation.Low
        )
    ) {
        Column(
            modifier = Modifier.padding(Spacing.Lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.Md)
        ) {
            Text(
                text = stringResource(R.string.home_scan_title),
                style = MaterialTheme.typography.titleMedium
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                ScanProgressRing(
                    progress = progress.fraction,
                    contentDescription = stringResource(
                        R.string.gallery_scan_description,
                        (progress.fraction * 100).toInt()
                    ),
                    size = 88.dp
                )
                Spacer(modifier = Modifier.width(Spacing.Lg))
                Text(
                    text = stringResource(
                        when (progress.state) {
                            ScanState.SCANNING,
                            ScanState.PROCESSING -> R.string.home_scan_progress_counts
                            ScanState.COMPLETED -> R.string.home_scan_completed
                            ScanState.FAILED -> R.string.home_scan_failed
                            ScanState.IDLE -> R.string.home_scan_idle_message
                        },
                        progress.scannedCount,
                        progress.totalCount
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
            }
            PrimaryButton(
                text = stringResource(R.string.home_scan_button),
                onClick = onScanNow,
                enabled = !isScanning
            )
        }
    }
}

@Composable
private fun rememberScreenshotDateLabel(millis: Long): String {
    val format = remember(millis) { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }
    return format.format(Date(millis))
}
