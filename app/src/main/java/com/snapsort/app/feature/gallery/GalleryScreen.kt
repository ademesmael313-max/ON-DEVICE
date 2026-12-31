@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package com.snapsort.app.feature.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.snapsort.app.R
import com.snapsort.app.core.ui.components.AnimatedCounter
import com.snapsort.app.core.ui.components.BottomBar
import com.snapsort.app.core.ui.components.BottomBarDestination
import com.snapsort.app.core.ui.components.EmptyState
import com.snapsort.app.core.ui.components.FolderCard
import com.snapsort.app.core.ui.components.PrimaryButton
import com.snapsort.app.core.ui.components.ScanProgressRing
import com.snapsort.app.core.ui.components.ScreenshotCard
import com.snapsort.app.core.ui.components.SearchBar
import com.snapsort.app.core.ui.components.ShimmerPlaceholder
import com.snapsort.app.core.ui.components.TagChip
import com.snapsort.app.core.ui.theme.CategoryColors
import com.snapsort.app.core.ui.theme.Spacing
import com.snapsort.app.core.ui.theme.SnapSortTheme
import com.snapsort.app.domain.model.ThemeMode

/**
 * Debug-only component gallery: every design-system component in
 * one scrollable screen. The route and the Settings entry point
 * are registered only when `BuildConfig.DEBUG` (see NavHost /
 * SettingsScreen), so release builds never expose it. Previews
 * below render it in both themes.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GalleryScreen() {
    var query by remember { mutableStateOf("") }
    var selectedTag by remember { mutableStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.gallery_title)) }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .fillMaxWidth()
                .padding(padding)
                .padding(horizontal = Spacing.Screen, vertical = Spacing.Lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.Xl)
        ) {
            GallerySection(titleRes = R.string.gallery_section_buttons) {
                PrimaryButton(
                    text = stringResource(R.string.gallery_demo_button),
                    onClick = {}
                )
            }

            GallerySection(titleRes = R.string.gallery_section_search) {
                SearchBar(
                    query = query,
                    onQueryChange = { query = it },
                    hint = stringResource(R.string.search_hint),
                    clearContentDescription = stringResource(R.string.search_clear)
                )
            }

            GallerySection(titleRes = R.string.gallery_section_tags) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                    verticalArrangement = Arrangement.spacedBy(Spacing.Sm)
                ) {
                    TagChip(
                        label = stringResource(R.string.gallery_tag_receipt),
                        color = CategoryColors.Receipts,
                        selected = selectedTag == 0,
                        onClick = { selectedTag = 0 }
                    )
                    TagChip(
                        label = stringResource(R.string.gallery_tag_address),
                        color = CategoryColors.Addresses,
                        selected = selectedTag == 1,
                        onClick = { selectedTag = 1 }
                    )
                    TagChip(
                        label = stringResource(R.string.gallery_tag_transfer),
                        color = CategoryColors.Transfers,
                        selected = selectedTag == 2,
                        onClick = { selectedTag = 2 }
                    )
                    TagChip(
                        label = stringResource(R.string.gallery_tag_note),
                        color = CategoryColors.Notes,
                        selected = selectedTag == 3,
                        onClick = { selectedTag = 3 }
                    )
                }
            }

            GallerySection(titleRes = R.string.gallery_section_counter) {
                AnimatedCounter(
                    value = 1284,
                    style = MaterialTheme.typography.headlineMedium
                )
            }

            GallerySection(titleRes = R.string.gallery_section_folders) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                    FolderCard(
                        name = stringResource(R.string.gallery_tag_receipt),
                        screenshotCount = 42,
                        countSuffix = stringResource(R.string.folders_screenshots_suffix),
                        color = CategoryColors.Receipts,
                        icon = Icons.Filled.ReceiptLong,
                        index = 0
                    )
                    FolderCard(
                        name = stringResource(R.string.gallery_tag_address),
                        screenshotCount = 7,
                        countSuffix = stringResource(R.string.folders_screenshots_suffix),
                        color = CategoryColors.Addresses,
                        icon = Icons.Filled.LocationOn,
                        index = 1
                    )
                    FolderCard(
                        name = stringResource(R.string.gallery_tag_transfer),
                        screenshotCount = 13,
                        countSuffix = stringResource(R.string.folders_screenshots_suffix),
                        color = CategoryColors.Transfers,
                        icon = Icons.Filled.Payments,
                        index = 2
                    )
                    FolderCard(
                        name = stringResource(R.string.gallery_tag_note),
                        screenshotCount = 0,
                        countSuffix = stringResource(R.string.folders_screenshots_suffix),
                        color = CategoryColors.Notes,
                        icon = Icons.Filled.StickyNote2,
                        index = 3
                    )
                }
            }

            GallerySection(titleRes = R.string.gallery_section_screenshot) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ScreenshotCard(
                        imageModel = null,
                        contentDescription = stringResource(
                            R.string.gallery_screenshot_description
                        ),
                        modifier = Modifier.weight(1f),
                        onClick = {},
                        index = 0
                    )
                    ScreenshotCard(
                        imageModel = null,
                        contentDescription = stringResource(
                            R.string.gallery_screenshot_description
                        ),
                        modifier = Modifier.weight(1f),
                        onClick = {},
                        index = 1
                    )
                }
            }

            GallerySection(titleRes = R.string.gallery_section_loading) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                    ShimmerPlaceholder(modifier = Modifier.height(Spacing.Xxl + Spacing.Lg))
                    ShimmerPlaceholder(modifier = Modifier.height(Spacing.Xxl + Spacing.Lg))
                }
            }

            GallerySection(titleRes = R.string.gallery_section_progress) {
                ScanProgressRing(
                    progress = 0.68f,
                    contentDescription = stringResource(
                        R.string.gallery_scan_description,
                        68
                    )
                )
            }

            GallerySection(titleRes = R.string.gallery_section_empty) {
                Box(modifier = Modifier.heightIn(min = Spacing.Xxl * 6)) {
                    EmptyState(
                        icon = Icons.Filled.Folder,
                        iconContentDescription = stringResource(R.string.gallery_section_empty),
                        title = stringResource(R.string.search_empty_title),
                        message = stringResource(R.string.search_empty_message)
                    )
                }
            }

            GallerySection(titleRes = R.string.gallery_section_bottom_bar) {
                BottomBar(
                    destinations = listOf(
                        BottomBarDestination(
                            label = stringResource(R.string.nav_home),
                            contentDescription = stringResource(
                                R.string.nav_home_content_description
                            ),
                            icon = Icons.Filled.Home,
                            selected = true,
                            onClick = {}
                        ),
                        BottomBarDestination(
                            label = stringResource(R.string.nav_search),
                            contentDescription = stringResource(
                                R.string.nav_search_content_description
                            ),
                            icon = Icons.Filled.Search,
                            selected = false,
                            onClick = {}
                        ),
                        BottomBarDestination(
                            label = stringResource(R.string.nav_folders),
                            contentDescription = stringResource(
                                R.string.nav_folders_content_description
                            ),
                            icon = Icons.Filled.Folder,
                            selected = false,
                            onClick = {}
                        ),
                        BottomBarDestination(
                            label = stringResource(R.string.nav_settings),
                            contentDescription = stringResource(
                                R.string.nav_settings_content_description
                            ),
                            icon = Icons.Filled.Settings,
                            selected = false,
                            onClick = {}
                        )
                    )
                )
            }

            Spacer(modifier = Modifier.height(Spacing.Xxl))
        }
    }
}

@Composable
private fun GallerySection(
    titleRes: Int,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
        content()
    }
}

@Preview(name = "Gallery — light", showBackground = true)
@Composable
private fun GalleryLightPreview() {
    SnapSortTheme(themeMode = ThemeMode.LIGHT, useDynamicColor = false) {
        GalleryScreen()
    }
}

@Preview(name = "Gallery — dark", showBackground = true)
@Composable
private fun GalleryDarkPreview() {
    SnapSortTheme(themeMode = ThemeMode.DARK, useDynamicColor = false) {
        GalleryScreen()
    }
}
