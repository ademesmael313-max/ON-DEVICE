@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package com.snapsort.app.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.PhotoAlbum
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.snapsort.app.BuildConfig
import com.snapsort.app.R
import com.snapsort.app.core.ui.components.BottomBarDestination
import com.snapsort.app.core.ui.components.FloatingBarReservedHeight
import com.snapsort.app.core.ui.components.FloatingBottomBar
import com.snapsort.app.core.ui.components.FloatingSelectionToolbar
import com.snapsort.app.core.ui.components.LocalBottomBarVisibility
import com.snapsort.app.feature.detail.DetailScreen
import com.snapsort.app.feature.folderdetail.FolderDetailScreen
import com.snapsort.app.feature.folders.FoldersScreen
import com.snapsort.app.feature.gallery.GalleryScreen
import com.snapsort.app.feature.home.HomeScreen
import com.snapsort.app.feature.onboarding.OnboardingScreen
import com.snapsort.app.feature.paywall.PaywallScreen
import com.snapsort.app.feature.rules.RulesScreen
import com.snapsort.app.feature.search.SearchScreen
import com.snapsort.app.feature.settings.SettingsScreen

private class BottomTab(
    val destination: Any,
    val labelRes: Int,
    val contentDescriptionRes: Int,
    val icon: ImageVector,
    val isCurrent: (NavDestination?) -> Boolean
)

private val BottomTabs = listOf(
    BottomTab(
        destination = HomeDestination,
        labelRes = R.string.nav_photos,
        contentDescriptionRes = R.string.nav_photos_content_description,
        icon = Icons.Filled.PhotoLibrary,
        isCurrent = { it.isDestination<HomeDestination>() }
    ),
    BottomTab(
        destination = SearchDestination,
        labelRes = R.string.nav_search,
        contentDescriptionRes = R.string.nav_search_content_description,
        icon = Icons.Filled.Search,
        isCurrent = { it.isDestination<SearchDestination>() }
    ),
    BottomTab(
        destination = FoldersDestination,
        labelRes = R.string.nav_albums,
        contentDescriptionRes = R.string.nav_albums_content_description,
        icon = Icons.Filled.PhotoAlbum,
        isCurrent = { it.isDestination<FoldersDestination>() }
    ),
    BottomTab(
        destination = SettingsDestination,
        labelRes = R.string.nav_library,
        contentDescriptionRes = R.string.nav_library_content_description,
        icon = Icons.Filled.LibraryBooks,
        isCurrent = { it.isDestination<SettingsDestination>() }
    )
)

/**
 * Type-safe destination check for Navigation 2.8 (the reified
 * `NavDestination.hasRoute<T>()` API only arrived in 2.9):
 * generated routes are the destination's fully-qualified class
 * name, followed by path args (`/…`) or query args (`?…`) for
 * data-class destinations.
 */
private fun NavDestination?.isDestination(fqcn: String): Boolean {
    val route = this?.route ?: return false
    return route == fqcn || route.startsWith("$fqcn/") || route.startsWith("$fqcn?")
}

private inline fun <reified T : Any> NavDestination?.isDestination(): Boolean =
    isDestination(T::class.qualifiedName.orEmpty())

/** The four tab roots (floating pill / rail destinations). */
private fun NavDestination?.isTabDestination(): Boolean =
    isDestination<HomeDestination>() ||
        isDestination<SearchDestination>() ||
        isDestination<FoldersDestination>() ||
        isDestination<SettingsDestination>()

/** Width at/above which the tab chrome becomes a navigation rail (tablets, unfolded foldables, landscape phones). */
private val RailMinWidth = 600.dp

/**
 * Root navigation graph. [startDestination] is a type-safe
 * destination object ([OnboardingDestination] on first launch,
 * [HomeDestination] afterwards). The whole graph sits inside a
 * [SharedTransitionLayout] so screenshot thumbnails on Home/Search
 * can shared-element morph into Detail. Predictive back is handled
 * by Navigation Compose plus `enableOnBackInvokedCallback` in the
 * manifest. The gallery route exists only in debug builds.
 *
 * Tab chrome:
 * - Compact widths: a floating pill bar (Photos/Search/Albums/
 *   Library) with a morphing indicator; it hides while the active
 *   tab scrolls down and returns on scroll up. While a folder
 *   multi-selection is active the pill morphs into an action
 *   toolbar instead.
 * - Widths >= [RailMinWidth]: a navigation rail; the selection
 *   toolbar still floats over the content.
 *
 * Tab switches use popUpTo(start) + saveState/restoreState, so
 * each tab keeps its own back stack and scroll position. The
 * content reserves [FloatingBarReservedHeight] at the bottom only
 * on compact widths while tab chrome is showing, so hiding the
 * pill never reflows the content.
 */
@Composable
fun SnapSortNavHost(
    startDestination: Any,
    navController: NavHostController = rememberNavController()
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isTabRoute = currentDestination.isTabDestination()
    val isFolderRoute = currentDestination.isDestination<FolderDestination>()

    val barVisibleState = remember { mutableStateOf(true) }
    val bottomBarVisibilityHandler = remember(barVisibleState) {
        { visible: Boolean -> barVisibleState.value = visible }
    }
    // Arriving on a (new) tab always starts with the bar shown.
    LaunchedEffect(currentDestination?.route) { barVisibleState.value = true }

    val folderSelection = remember { FolderSelectionState() }
    val showSelectionToolbar = isFolderRoute && folderSelection.isActive

    fun navigateToTab(destination: Any) {
        navController.navigate(destination) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    SharedTransitionLayout {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= RailMinWidth
            val showTabChrome = isTabRoute || showSelectionToolbar
            val navBarBottom = with(LocalDensity.current) {
                WindowInsets.navigationBars.getBottom(this).toDp()
            }
            Row(modifier = Modifier.fillMaxSize()) {
                // The rail slot always occupies this position in the
                // tree (width collapses to 0 when unused) so the
                // NavHost subtree never moves across width classes.
                Box(
                    modifier = Modifier
                        .width(if (useRail && isTabRoute) 80.dp else 0.dp)
                        .fillMaxHeight()
                ) {
                    if (useRail && isTabRoute) {
                        NavigationRail(modifier = Modifier.fillMaxHeight()) {
                            BottomTabs.forEach { tab ->
                                NavigationRailItem(
                                    selected = tab.isCurrent(currentDestination),
                                    onClick = { navigateToTab(tab.destination) },
                                    icon = {
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = stringResource(
                                                tab.contentDescriptionRes
                                            )
                                        )
                                    },
                                    label = {
                                        Text(text = stringResource(tab.labelRes))
                                    }
                                )
                            }
                        }
                    }
                }
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    CompositionLocalProvider(
                        LocalBottomBarVisibility provides bottomBarVisibilityHandler
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = startDestination,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(
                                    bottom = if (!useRail && showTabChrome) {
                                        FloatingBarReservedHeight + navBarBottom
                                    } else {
                                        0.dp
                                    }
                                )
                        ) {
                            composable<OnboardingDestination> {
                                OnboardingScreen(
                                    onFinished = {
                                        navController.navigate(HomeDestination) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                inclusive = true
                                            }
                                        }
                                    }
                                )
                            }
                            composable<HomeDestination> {
                                HomeScreen(
                                    onOpenSearch = {
                                        navController.navigate(SearchDestination)
                                    },
                                    onOpenDetail = { screenshotId, siblingIds ->
                                        navController.navigate(
                                            DetailDestination(
                                                screenshotId = screenshotId,
                                                siblingIds = siblingIds
                                            )
                                        )
                                    },
                                    onOpenFolder = { folderId ->
                                        navController.navigate(FolderDestination(folderId))
                                    },
                                    sharedTransitionScope = this@SharedTransitionLayout,
                                    animatedVisibilityScope = this
                                )
                            }
                            composable<SearchDestination> {
                                SearchScreen(
                                    onOpenDetail = { screenshotId, siblingIds, query ->
                                        navController.navigate(
                                            DetailDestination(
                                                screenshotId = screenshotId,
                                                siblingIds = siblingIds,
                                                highlightQuery = query
                                            )
                                        )
                                    },
                                    sharedTransitionScope = this@SharedTransitionLayout,
                                    animatedVisibilityScope = this
                                )
                            }
                            composable<FoldersDestination> {
                                FoldersScreen(
                                    onOpenFolder = { folderId ->
                                        navController.navigate(FolderDestination(folderId))
                                    }
                                )
                            }
                            composable<FolderDestination> {
                                FolderDetailScreen(
                                    onBack = { navController.popBackStack() },
                                    onOpenDetail = { screenshotId, siblingIds ->
                                        navController.navigate(
                                            DetailDestination(
                                                screenshotId = screenshotId,
                                                siblingIds = siblingIds
                                            )
                                        )
                                    },
                                    sharedTransitionScope = this@SharedTransitionLayout,
                                    animatedVisibilityScope = this,
                                    selectionState = folderSelection
                                )
                            }
                            composable<DetailDestination> {
                                DetailScreen(
                                    onBack = { navController.popBackStack() },
                                    sharedTransitionScope = this@SharedTransitionLayout,
                                    animatedVisibilityScope = this
                                )
                            }
                            composable<RulesDestination> {
                                RulesScreen(
                                    onBack = { navController.popBackStack() },
                                    onOpenPaywall = {
                                        navController.navigate(PaywallDestination)
                                    }
                                )
                            }
                            composable<PaywallDestination> {
                                PaywallScreen(
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable<SettingsDestination> {
                                SettingsScreen(
                                    onOpenRules = {
                                        navController.navigate(RulesDestination)
                                    },
                                    onOpenPaywall = {
                                        navController.navigate(PaywallDestination)
                                    },
                                    onOpenGallery = {
                                        navController.navigate(GalleryDestination)
                                    }
                                )
                            }
                            if (BuildConfig.DEBUG) {
                                composable<GalleryDestination> {
                                    GalleryScreen()
                                }
                            }
                        }
                    }
                    if (!useRail && isTabRoute) {
                        FloatingBottomBar(
                            destinations = BottomTabs.map { tab ->
                                BottomBarDestination(
                                    label = stringResource(tab.labelRes),
                                    contentDescription = stringResource(
                                        tab.contentDescriptionRes
                                    ),
                                    icon = tab.icon,
                                    selected = tab.isCurrent(currentDestination),
                                    onClick = { navigateToTab(tab.destination) }
                                )
                            },
                            visible = barVisibleState.value,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                    AnimatedVisibility(
                        visible = showSelectionToolbar,
                        enter = fadeIn() + slideInVertically { it },
                        exit = fadeOut() + slideOutVertically { it },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        FloatingSelectionToolbar(
                            count = folderSelection.count,
                            onClose = { folderSelection.onClear?.invoke() },
                            onFavorite = { folderSelection.onFavorite?.invoke() },
                            onShare = { folderSelection.onShare?.invoke() },
                            onArchive = { folderSelection.onArchive?.invoke() },
                            onDelete = { folderSelection.onDelete?.invoke() }
                        )
                    }
                }
            }
        }
    }
}
