@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package com.snapsort.app.feature.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import com.snapsort.app.R
import com.snapsort.app.core.ui.components.EmptyState
import com.snapsort.app.core.ui.components.bottomBarHideNestedScroll
import com.snapsort.app.core.ui.components.ScreenshotCard
import com.snapsort.app.core.ui.components.SearchBar
import com.snapsort.app.core.ui.components.screenshotSharedElementKey
import com.snapsort.app.core.ui.theme.Spacing
import com.snapsort.app.domain.model.ScreenshotCategory
import com.snapsort.app.domain.model.SearchHit
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Search: animated expanding search bar over debounced FTS
 * results. Filter chips (category, date range, tag, has-amount),
 * recent searches with clear, snippet rows with highlighted
 * matches, and paged loading so 5,000-item libraries stay fast
 * (<200ms per query: FTS5 answers in single-digit ms; the 180ms
 * debounce only prevents per-keystroke churn). Result rows
 * animate moves when pages/filters reorder them.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SearchScreen(
    onOpenDetail: (Long, List<Long>, String?) -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    viewModel: SearchViewModel = hiltViewModel()
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val categoryFilter by viewModel.categoryFilter.collectAsStateWithLifecycle()
    val dateFilter by viewModel.dateFilter.collectAsStateWithLifecycle()
    val tagFilter by viewModel.tagFilter.collectAsStateWithLifecycle()
    val hasAmountOnly by viewModel.hasAmountOnly.collectAsStateWithLifecycle()
    val tags by viewModel.tags.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()

    var expanded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(250)
        expanded = true
    }

    val filtersActive = categoryFilter != SearchCategoryFilter.ALL ||
        dateFilter != SearchDateFilter.ANY ||
        tagFilter != null ||
        hasAmountOnly

    val pagingItems = viewModel.results.collectAsLazyPagingItems()
    val snapshotItems = pagingItems.itemSnapshotList.items
    val listState = rememberLazyListState()

    LaunchedEffect(snapshotItems.size) {
        if (snapshotItems.isNotEmpty()) {
            pagingItems[snapshotItems.lastIndex]
        }
    }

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
            // Animated expanding search bar.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.Screen, vertical = Spacing.Sm)
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = expanded,
                    enter = fadeIn() + expandHorizontally(expandFrom = Alignment.Start),
                    exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.Start)
                ) {
                    SearchBar(
                        query = query,
                        onQueryChange = viewModel::onQueryChange,
                        hint = stringResource(R.string.search_hint),
                        clearContentDescription = stringResource(R.string.search_clear),
                        onSearch = viewModel::recordRecentSearch
                    )
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = !expanded,
                    enter = fadeIn() + expandHorizontally(),
                    exit = fadeOut() + shrinkHorizontally()
                ) {
                    Surface(
                        onClick = { expanded = true },
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = Spacing.Lg)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = stringResource(R.string.search_expand_description),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(Spacing.Sm))
                            Text(
                                text = stringResource(R.string.search_hint),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (expanded) {
                FilterChipRows(
                    categoryFilter = categoryFilter,
                    dateFilter = dateFilter,
                    tagFilter = tagFilter,
                    hasAmountOnly = hasAmountOnly,
                    tags = tags.map { it.id to it.name },
                    onCategoryChange = viewModel::setCategoryFilter,
                    onDateChange = viewModel::setDateFilter,
                    onTagChange = viewModel::setTagFilter,
                    onHasAmountChange = viewModel::setHasAmountOnly
                )
            }

            Box(modifier = Modifier.fillMaxSize()) {
                when {
                    query.isBlank() && !filtersActive -> {
                        if (recentSearches.isEmpty()) {
                            EmptyState(
                                icon = Icons.Filled.Search,
                                iconContentDescription = stringResource(R.string.search_empty_title),
                                title = stringResource(R.string.search_empty_title),
                                message = stringResource(R.string.search_empty_message)
                            )
                        } else {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = Spacing.Screen)
                                ) {
                                    Text(
                                        text = stringResource(R.string.search_recent_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = viewModel::clearRecentSearches,
                                        modifier = Modifier.sizeIn(
                                            minWidth = 48.dp,
                                            minHeight = 48.dp
                                        )
                                    ) {
                                        Text(text = stringResource(R.string.search_clear_recents))
                                    }
                                }
                                LazyColumn(
                                    contentPadding = PaddingValues(horizontal = Spacing.Screen)
                                ) {
                                    items(
                                        items = recentSearches,
                                        key = { recent -> recent }
                                    ) { recent ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable(role = Role.Button) {
                                                    viewModel.useRecentSearch(recent)
                                                }
                                                .sizeIn(minHeight = 48.dp)
                                                .padding(vertical = Spacing.Sm)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.History,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(modifier = Modifier.width(Spacing.Sm))
                                            Text(
                                                text = recent,
                                                style = MaterialTheme.typography.bodyLarge
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    snapshotItems.isEmpty() -> {
                        when (val refresh = pagingItems.loadState.refresh) {
                            is LoadState.Loading -> {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator()
                                }
                            }
                            is LoadState.Error -> {
                                EmptyState(
                                    icon = Icons.Filled.ErrorOutline,
                                    iconContentDescription = stringResource(
                                        R.string.search_no_results_title
                                    ),
                                    title = stringResource(R.string.search_no_results_title),
                                    message = stringResource(R.string.common_error_generic),
                                    actionLabel = stringResource(R.string.common_retry),
                                    onAction = { pagingItems.retry() }
                                )
                            }
                            is LoadState.NotLoading -> {
                                EmptyState(
                                    icon = Icons.Filled.Search,
                                    iconContentDescription = stringResource(
                                        R.string.search_no_results_title
                                    ),
                                    title = stringResource(R.string.search_no_results_title),
                                    message = if (query.isBlank()) {
                                        stringResource(R.string.search_no_filtered_message)
                                    } else {
                                        stringResource(
                                            R.string.search_no_results_message,
                                            query.trim()
                                        )
                                    }
                                )
                            }
                        }
                    }
                    else -> {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(Spacing.Screen),
                            verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
                            modifier = Modifier.fillMaxSize().bottomBarHideNestedScroll()
                        ) {
                            item(key = "result-count") {
                                Text(
                                    text = stringResource(
                                        R.string.search_result_count,
                                        snapshotItems.size
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            items(
                                count = snapshotItems.size,
                                key = { index -> snapshotItems[index].screenshot.id }
                            ) { index ->
                                val hit = snapshotItems[index]
                                SearchResultRow(
                                    hit = hit,
                                    modifier = Modifier.animateItem(),
                                    sharedTransitionScope = sharedTransitionScope,
                                    animatedVisibilityScope = animatedVisibilityScope,
                                    onClick = {
                                        viewModel.recordRecentSearch()
                                        onOpenDetail(
                                            hit.screenshot.id,
                                            snapshotItems.map { it.screenshot.id },
                                            query.trim().ifBlank { null }
                                        )
                                    }
                                )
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
    }
}

@Composable
private fun FilterChipRows(
    categoryFilter: SearchCategoryFilter,
    dateFilter: SearchDateFilter,
    tagFilter: Long?,
    hasAmountOnly: Boolean,
    tags: List<Pair<Long, String>>,
    onCategoryChange: (SearchCategoryFilter) -> Unit,
    onDateChange: (SearchDateFilter) -> Unit,
    onTagChange: (Long?) -> Unit,
    onHasAmountChange: (Boolean) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = Spacing.Screen)
        ) {
            FilterChip(
                selected = categoryFilter == SearchCategoryFilter.ALL,
                onClick = { onCategoryChange(SearchCategoryFilter.ALL) },
                label = { Text(text = stringResource(R.string.search_chip_all)) }
            )
            FilterChip(
                selected = categoryFilter == SearchCategoryFilter.RECEIPT,
                onClick = { onCategoryChange(SearchCategoryFilter.RECEIPT) },
                label = { Text(text = stringResource(R.string.search_chip_receipts)) }
            )
            FilterChip(
                selected = categoryFilter == SearchCategoryFilter.MONEY_TRANSFER,
                onClick = { onCategoryChange(SearchCategoryFilter.MONEY_TRANSFER) },
                label = { Text(text = stringResource(R.string.search_chip_transfers)) }
            )
            FilterChip(
                selected = categoryFilter == SearchCategoryFilter.ADDRESS,
                onClick = { onCategoryChange(SearchCategoryFilter.ADDRESS) },
                label = { Text(text = stringResource(R.string.search_chip_addresses)) }
            )
            FilterChip(
                selected = categoryFilter == SearchCategoryFilter.NOTE,
                onClick = { onCategoryChange(SearchCategoryFilter.NOTE) },
                label = { Text(text = stringResource(R.string.search_chip_notes)) }
            )
            FilterChip(
                selected = categoryFilter == SearchCategoryFilter.CHAT,
                onClick = { onCategoryChange(SearchCategoryFilter.CHAT) },
                label = { Text(text = stringResource(R.string.search_chip_chats)) }
            )
            FilterChip(
                selected = categoryFilter == SearchCategoryFilter.CODE_TICKET,
                onClick = { onCategoryChange(SearchCategoryFilter.CODE_TICKET) },
                label = { Text(text = stringResource(R.string.search_chip_codes)) }
            )
            FilterChip(
                selected = categoryFilter == SearchCategoryFilter.OTHER,
                onClick = { onCategoryChange(SearchCategoryFilter.OTHER) },
                label = { Text(text = stringResource(R.string.search_chip_other)) }
            )
            FilterChip(
                selected = categoryFilter == SearchCategoryFilter.NEEDS_REVIEW,
                onClick = { onCategoryChange(SearchCategoryFilter.NEEDS_REVIEW) },
                label = { Text(text = stringResource(R.string.search_chip_needs_review)) }
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = Spacing.Screen)
        ) {
            FilterChip(
                selected = dateFilter == SearchDateFilter.ANY,
                onClick = { onDateChange(SearchDateFilter.ANY) },
                label = { Text(text = stringResource(R.string.search_date_any)) }
            )
            FilterChip(
                selected = dateFilter == SearchDateFilter.TODAY,
                onClick = { onDateChange(SearchDateFilter.TODAY) },
                label = { Text(text = stringResource(R.string.search_date_today)) }
            )
            FilterChip(
                selected = dateFilter == SearchDateFilter.LAST_7_DAYS,
                onClick = { onDateChange(SearchDateFilter.LAST_7_DAYS) },
                label = { Text(text = stringResource(R.string.search_date_7d)) }
            )
            FilterChip(
                selected = dateFilter == SearchDateFilter.LAST_30_DAYS,
                onClick = { onDateChange(SearchDateFilter.LAST_30_DAYS) },
                label = { Text(text = stringResource(R.string.search_date_30d)) }
            )
            FilterChip(
                selected = hasAmountOnly,
                onClick = { onHasAmountChange(!hasAmountOnly) },
                label = { Text(text = stringResource(R.string.search_has_amount)) }
            )
            tags.forEach { (tagId, tagName) ->
                FilterChip(
                    selected = tagFilter == tagId,
                    onClick = { onTagChange(tagId) },
                    label = { Text(text = tagName) }
                )
            }
        }
    }
}

@Composable
private fun SearchResultRow(
    hit: SearchHit,
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    onClick: () -> Unit
) {
    val screenshot = hit.screenshot
    val dateLabel = remember(screenshot.dateTakenMillis) {
        SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
            .format(Date(screenshot.dateTakenMillis))
    }
    val highlightColor = MaterialTheme.colorScheme.primaryContainer
    val categoryLabel = categoryLabelRes(screenshot.category, screenshot.isNeedsReview)

    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = Spacing.Xs)
    ) {
        ScreenshotCard(
            imageModel = screenshot.contentUri,
            contentDescription = stringResource(
                R.string.home_screenshot_description,
                dateLabel
            ),
            onClick = onClick,
            sharedKey = screenshotSharedElementKey(screenshot.id),
            sharedTransitionScope = sharedTransitionScope,
            animatedVisibilityScope = animatedVisibilityScope,
            modifier = Modifier.width(76.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (hit.snippet.isBlank()) {
                    buildAnnotatedString { append(dateLabel) }
                } else {
                    snippetAnnotatedString(hit.snippet, highlightColor)
                },
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(Spacing.Xs))
            Text(
                text = if (categoryLabel != null) {
                    stringResource(R.string.search_snippet_fallback_date, dateLabel) +
                        " • " + stringResource(categoryLabel)
                } else {
                    dateLabel
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun categoryLabelRes(category: String?, isNeedsReview: Boolean): Int? {
    if (isNeedsReview) return R.string.search_chip_needs_review
    return when (ScreenshotCategory.fromStored(category)) {
        ScreenshotCategory.RECEIPT -> R.string.search_chip_receipts
        ScreenshotCategory.MONEY_TRANSFER -> R.string.search_chip_transfers
        ScreenshotCategory.ADDRESS -> R.string.search_chip_addresses
        ScreenshotCategory.NOTE -> R.string.search_chip_notes
        ScreenshotCategory.CHAT -> R.string.search_chip_chats
        ScreenshotCategory.CODE_TICKET -> R.string.search_chip_codes
        ScreenshotCategory.OTHER -> R.string.search_chip_other
        null -> null
    }
}

/** Parses FTS `snippet()` markers (`[` … `]`) into highlighted text. */
private fun snippetAnnotatedString(
    snippet: String,
    highlightColor: androidx.compose.ui.graphics.Color
) = buildAnnotatedString {
    var highlighted = false
    for (char in snippet) {
        when (char) {
            '[' -> highlighted = true
            ']' -> highlighted = false
            else -> {
                if (highlighted) {
                    withStyle(SpanStyle(background = highlightColor)) {
                        append(char)
                    }
                } else {
                    append(char)
                }
            }
        }
    }
}
