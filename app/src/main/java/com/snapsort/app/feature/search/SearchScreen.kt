package com.snapsort.app.feature.search

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.snapsort.app.R
import com.snapsort.app.core.ui.components.EmptyState
import com.snapsort.app.core.ui.components.ScreenshotCard
import com.snapsort.app.core.ui.components.SearchBar
import com.snapsort.app.core.ui.components.screenshotSharedElementKey
import com.snapsort.app.core.ui.theme.Spacing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Search screen: [SearchBar] over recognized text (FTS-backed
 * repository arrives with scanning/OCR), results as a lazy
 * [ScreenshotCard] grid that shares thumbnails with Detail.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    onOpenDetail: (Long, List<Long>, String?) -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    viewModel: SearchViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.search_title)) }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            SearchBar(
                query = uiState.query,
                onQueryChange = viewModel::onQueryChange,
                hint = stringResource(R.string.search_hint),
                clearContentDescription = stringResource(R.string.search_clear),
                modifier = Modifier.padding(Spacing.Screen)
            )

            when {
                uiState.query.isBlank() -> {
                    EmptyState(
                        icon = Icons.Filled.Search,
                        iconContentDescription = stringResource(R.string.search_empty_title),
                        title = stringResource(R.string.search_empty_title),
                        message = stringResource(R.string.search_empty_message)
                    )
                }
                uiState.results.isEmpty() -> {
                    EmptyState(
                        icon = Icons.Filled.Search,
                        iconContentDescription = stringResource(R.string.search_no_results_title),
                        title = stringResource(R.string.search_no_results_title),
                        message = stringResource(
                            R.string.search_no_results_message,
                            uiState.query
                        )
                    )
                }
                else -> {
                    Text(
                        text = stringResource(
                            R.string.search_result_count,
                            uiState.results.size
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(
                            horizontal = Spacing.Screen,
                            vertical = Spacing.Sm
                        )
                    )
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 120.dp),
                        contentPadding = PaddingValues(Spacing.Screen),
                        verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(
                            items = uiState.results,
                            key = { _, screenshot -> screenshot.id }
                        ) { index, screenshot ->
                            val dateLabel =
                                rememberScreenshotDateLabel(screenshot.dateTakenMillis)
                            ScreenshotCard(
                                imageModel = screenshot.contentUri,
                                contentDescription = stringResource(
                                    R.string.home_screenshot_description,
                                    dateLabel
                                ),
                                onClick = {
                                    onOpenDetail(
                                        screenshot.id,
                                        uiState.results.map { it.id },
                                        uiState.query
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
        }
    }
}

@Composable
private fun rememberScreenshotDateLabel(millis: Long): String {
    val format = remember(millis) { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }
    return format.format(Date(millis))
}
