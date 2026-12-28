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
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.snapsort.app.R
import com.snapsort.app.feature.folders.FoldersScreen
import com.snapsort.app.feature.home.HomeScreen
import com.snapsort.app.feature.onboarding.OnboardingScreen
import com.snapsort.app.feature.search.SearchScreen
import com.snapsort.app.feature.settings.SettingsScreen

private data class BottomDestination(
    val route: String,
    val labelRes: Int,
    val contentDescriptionRes: Int,
    val icon: ImageVector
)

private val BottomDestinations = listOf(
    BottomDestination(
        route = SnapSortRoute.HOME,
        labelRes = R.string.nav_home,
        contentDescriptionRes = R.string.nav_home_content_description,
        icon = Icons.Filled.Home
    ),
    BottomDestination(
        route = SnapSortRoute.SEARCH,
        labelRes = R.string.nav_search,
        contentDescriptionRes = R.string.nav_search_content_description,
        icon = Icons.Filled.Search
    ),
    BottomDestination(
        route = SnapSortRoute.FOLDERS,
        labelRes = R.string.nav_folders,
        contentDescriptionRes = R.string.nav_folders_content_description,
        icon = Icons.Filled.Folder
    ),
    BottomDestination(
        route = SnapSortRoute.SETTINGS,
        labelRes = R.string.nav_settings,
        contentDescriptionRes = R.string.nav_settings_content_description,
        icon = Icons.Filled.Settings
    )
)

/**
 * Root navigation. The bottom bar is hidden on onboarding so the
 * welcome flow is full-screen. Tab switches pop back to the start
 * destination to keep the back stack shallow.
 */
@Composable
fun SnapSortNavHost(
    startDestination: String,
    navController: NavHostController = rememberNavController()
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = currentRoute != SnapSortRoute.ONBOARDING

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    BottomDestinations.forEach { destination ->
                        val selected = currentRoute == destination.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(destination.route) {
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
            composable(SnapSortRoute.ONBOARDING) {
                OnboardingScreen(
                    onFinished = {
                        navController.navigate(SnapSortRoute.HOME) {
                            popUpTo(SnapSortRoute.ONBOARDING) { inclusive = true }
                        }
                    }
                )
            }
            composable(SnapSortRoute.HOME) {
                HomeScreen(
                    onOpenSearch = {
                        navController.navigate(SnapSortRoute.SEARCH)
                    }
                )
            }
            composable(SnapSortRoute.SEARCH) {
                SearchScreen()
            }
            composable(SnapSortRoute.FOLDERS) {
                FoldersScreen()
            }
            composable(SnapSortRoute.SETTINGS) {
                SettingsScreen()
            }
        }
    }
}
