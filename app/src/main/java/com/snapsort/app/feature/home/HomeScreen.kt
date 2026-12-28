package com.snapsort.app.feature.home

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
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
import com.snapsort.app.R
import com.snapsort.app.core.common.MediaPermission
import com.snapsort.app.core.ui.UiState
import com.snapsort.app.core.ui.components.EmptyState
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import com.snapsort.app.core.ui.components.AnimatedCounter
import com.snapsort.app.core.ui.components.ScreenshotCard
import com.snapsort.app.core.ui.components.screenshotSharedElementKey
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.snapsort.app.core.ui.theme.Spacing

/**
 * Home: screenshot grid with permission banner and empty state.
 * Phase 1 shows database contents (empty until Phase 2 scanning).
 * Grid uses lazy composition so 5,000+ items scroll smoothly.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenSearch: () -> Unit,
    onOpenDetail: (Long) -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var permissionGranted by remember {
        mutableStateOf(MediaPermission.isGranted(context))
    }
    var permissionDeniedOnce by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
        if (!granted) permissionDeniedOnce = true
    }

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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (!permissionGranted) {
                PermissionBanner(
                    deniedOnce = permissionDeniedOnce,
                    onGrant = { permissionLauncher.launch(MediaPermission.requiredPermission()) },
                    onOpenSettings = {
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        )
                        context.startActivity(intent)
                    }
                )
            }

            when (val state = uiState) {
                UiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.semantics {
                                contentDescription = context.getString(R.string.home_loading)
                            }
                        )
                    }
                }
                UiState.Empty -> {
                    EmptyState(
                        icon = Icons.Filled.Image,
                        iconContentDescription = stringResource(R.string.home_empty_title),
                        title = stringResource(R.string.home_empty_title),
                        message = stringResource(R.string.home_empty_message)
                    )
                }
                is UiState.Error -> {
                    EmptyState(
                        icon = Icons.Filled.ErrorOutline,
                        iconContentDescription = stringResource(R.string.home_error_title),
                        title = stringResource(R.string.home_error_title),
                        message = stringResource(state.messageRes)
                    )
                }
                is UiState.Content -> {
                    Row(
                        modifier = Modifier.padding(
                            horizontal = Spacing.Screen,
                            vertical = Spacing.Sm
                        ),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.Xs)
                    ) {
                        AnimatedCounter(
                            value = state.data.size,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = stringResource(R.string.home_screenshots_suffix),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 120.dp),
                        contentPadding = PaddingValues(Spacing.Screen),
                        verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(
                            items = state.data,
                            key = { _, screenshot -> screenshot.id }
                        ) { index, screenshot ->
                            val dateLabel = rememberScreenshotDateLabel(screenshot.dateTakenMillis)
                            ScreenshotCard(
                                imageModel = screenshot.contentUri,
                                contentDescription = stringResource(
                                    R.string.home_screenshot_description,
                                    dateLabel
                                ),
                                onClick = { onOpenDetail(screenshot.id) },
                                index = index,
                                sharedKey = screenshotSharedElementKey(screenshot.id),
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animatedVisibilityScope
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionBanner(
    deniedOnce: Boolean,
    onGrant: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.home_permission_title),
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (deniedOnce) {
                    stringResource(R.string.home_permission_denied_message)
                } else {
                    stringResource(R.string.home_permission_message)
                },
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onGrant,
                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Text(text = stringResource(R.string.home_permission_grant))
            }
            TextButton(
                onClick = onOpenSettings,
                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Text(text = stringResource(R.string.home_permission_open_settings))
            }
        }
    }
}

@Composable
private fun rememberScreenshotDateLabel(millis: Long): String {
    val format = remember(millis) { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }
    return format.format(Date(millis))
}
