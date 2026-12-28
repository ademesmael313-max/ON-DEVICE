package com.snapsort.app.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.snapsort.app.R
import com.snapsort.app.feature.detail.DetailScreen
import com.snapsort.app.feature.folders.FoldersScreen
import com.snapsort.app.feature.home.HomeScreen
import com.snapsort.app.feature.onboarding.OnboardingScreen
import com.snapsort.app.feature.paywall.PaywallScreen
import com.snapsort.app.feature.rules.RulesScreen
import com.snapsort.app.feature.search.SearchScreen
import com.snapsort.app.feature.settings.SettingsScreen

private class BottomDestination(
    val destination: Any,
    val labelRes: Int,
    val contentDescriptionRes: Int,
    val icon: ImageVector,
    val isCurrent: (NavDestination?) -> Boolean
)

private val BottomDestinations = listOf(
    BottomDestination(
        destination = HomeDestination,
        labelRes = R.string.nav_home,
        contentDescriptionRes = R.string.nav_home_content_description,
        icon = Icons.Filled.Home,
        isCurrent = { it?.hasRoute<HomeDestination>() == true }
    ),
    BottomDestination(
        destination = SearchDestination,
        labelRes = R.string.nav_search,
        contentDescriptionRes = R.string.nav_search_content_description,
        icon = Icons.Filled.Search,
        isCurrent = { it?.hasRoute<SearchDestination>() == true }
    ),
    BottomDestination(
        destination = FoldersDestination,
        labelRes = R.string.nav_folders,
        contentDescriptionRes = R.string.nav_folders_content_description,
        icon = Icons.Filled.Folder,
        isCurrent = { it?.hasRoute<FoldersDestination>() == true }
    ),
    BottomDestination(
        destination = SettingsDestination,
        labelRes = R.string.nav_settings,
        contentDescriptionRes = R.string.nav_settings_content_description,
        icon = Icons.Filled.Settings,
        isCurrent = { it?.hasRoute<SettingsDestination>() == true }
    )
)

/**
 * Destinations that render full-screen without the bottom bar:
 * onboarding (first run) and the secondary detail/rules/paywall
 * screens pushed on top of the tabs.
 */
private fun isBottomBarVisible(destination: NavDestination?): Boolean {
    if (destination == null) return true
    return !destination.hasRoute<OnboardingDestination>() &&
        !destination.hasRoute<DetailDestination>() &&
        !destination.hasRoute<RulesDestination>() &&
        !destination.hasRoute<PaywallDestination>()
}

/**
 * Root navigation graph. [startDestination] is a type-safe
 * destination object ([OnboardingDestination] on first launch,
 * [HomeDestination] afterwards). Tab switches pop back to the
 * start destination to keep the back stack shallow; secondary
 * destinations (detail, rules, paywall) are pushed normally.
 */
@Composable
fun SnapSortNavHost(
    startDestination: Any,
    navController: NavHostController = rememberNavController()
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val showBottomBar = isBottomBarVisible(currentDestination)

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    BottomDestinations.forEach { destination ->
                        NavigationBarItem(
                            selected = destination.isCurrent(currentDestination),
                            onClick = {
                                navController.navigate(destination.destination) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = destination.icon,
                                    contentDescription = stringResource(destination.contentDescriptionRes)
                                )
                            },
                            label = { Text(text = stringResource(destination.labelRes)) }
                        )
                    }
                }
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
                    onOpenDetail = { screenshotId ->
                        navController.navigate(DetailDestination(screenshotId))
                    }
                )
            }
            composable<SearchDestination> {
                SearchScreen(
                    onOpenDetail = { screenshotId ->
                        navController.navigate(DetailDestination(screenshotId))
                    }
                )
            }
            composable<FoldersDestination> {
                FoldersScreen()
            }
            composable<DetailDestination> { backStackEntry ->
                val detail: DetailDestination = backStackEntry.toRoute()
                DetailScreen(
                    screenshotId = detail.screenshotId,
                    onBack = { navController.popBackStack() }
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
                    }
                )
            }
        }
    }
}
