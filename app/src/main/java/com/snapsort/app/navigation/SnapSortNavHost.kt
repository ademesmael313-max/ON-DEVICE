@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package com.snapsort.app.navigation

import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.snapsort.app.BuildConfig
import com.snapsort.app.R
import com.snapsort.app.core.ui.components.BottomBar
import com.snapsort.app.core.ui.components.BottomBarDestination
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
        labelRes = R.string.nav_home,
        contentDescriptionRes = R.string.nav_home_content_description,
        icon = Icons.Filled.Home,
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
        labelRes = R.string.nav_folders,
        contentDescriptionRes = R.string.nav_folders_content_description,
        icon = Icons.Filled.Folder,
        isCurrent = { it.isDestination<FoldersDestination>() }
    ),
    BottomTab(
        destination = SettingsDestination,
        labelRes = R.string.nav_settings,
        contentDescriptionRes = R.string.nav_settings_content_description,
        icon = Icons.Filled.Settings,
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

/**
 * Full-screen destinations render without the bottom bar:
 * onboarding (first run) and the secondary screens pushed on top
 * of the tabs (detail, rules, paywall, gallery).
 */
private fun isBottomBarVisible(destination: NavDestination?): Boolean {
    if (destination == null) return true
    return !destination.isDestination<OnboardingDestination>() &&
        !destination.isDestination<DetailDestination>() &&
        !destination.isDestination<FolderDestination>() &&
        !destination.isDestination<RulesDestination>() &&
        !destination.isDestination<PaywallDestination>() &&
        !destination.isDestination<GalleryDestination>()
}

/**
 * Root navigation graph. [startDestination] is a type-safe
 * destination object ([OnboardingDestination] on first launch,
 * [HomeDestination] afterwards). The whole graph sits inside a
 * [SharedTransitionLayout] so screenshot thumbnails on Home/Search
 * can shared-element morph into Detail. Predictive back is handled
 * by Navigation Compose plus `enableOnBackInvokedCallback` in the
 * manifest. The gallery route exists only in debug builds.
 */
@Composable
fun SnapSortNavHost(
    startDestination: Any,
    navController: NavHostController = rememberNavController()
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val showBottomBar = isBottomBarVisible(currentDestination)

    SharedTransitionLayout {
        Scaffold(
            bottomBar = {
                if (showBottomBar) {
                    BottomBar(
                        destinations = BottomTabs.map { tab ->
                            BottomBarDestination(
                                label = stringResource(tab.labelRes),
                                contentDescription = stringResource(
                                    tab.contentDescriptionRes
                                ),
                                icon = tab.icon,
                                selected = tab.isCurrent(currentDestination),
                                onClick = {
                                    navController.navigate(tab.destination) {
                                        popUpTo(
                                            navController.graph.findStartDestination().id
                                        ) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            )
                        }
                    )
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = startDestination,
                modifier = Modifier.padding(innerPadding)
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
                        onOpenPaywall = {
                            navController.navigate(PaywallDestination)
                        },
                        onOpenDetail = { screenshotId, siblingIds ->
                            navController.navigate(
                                DetailDestination(
                                    screenshotId = screenshotId,
                                    siblingIds = siblingIds
                                )
                            )
                        },
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = this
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
    }
}
