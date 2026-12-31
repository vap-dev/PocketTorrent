package com.vap.pockettorrent.ui.nav

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.vap.pockettorrent.ui.add.AddTorrentScreen
import com.vap.pockettorrent.ui.detail.DetailScreen
import com.vap.pockettorrent.ui.downloads.DownloadsScreen
import com.vap.pockettorrent.ui.intent.IncomingAddRequest
import com.vap.pockettorrent.ui.settings.SettingsScreen
import com.vap.pockettorrent.ui.theme.PocketColors

object Routes {
    const val DOWNLOADS = "downloads"
    const val ADD = "add"
    const val SETTINGS = "settings"
    const val DETAIL = "detail/{infoHash}"

    fun detail(infoHash: String) = "detail/$infoHash"
}

private data class TabItem(
    val route: String,
    val label: String
)

@Composable
fun AppNavHost(
    pendingAdd: IncomingAddRequest? = null,
    onAddConsumed: (Long) -> Unit = {}
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val tabs = listOf(
        TabItem(Routes.DOWNLOADS, "Торренты"),
        TabItem(Routes.ADD, "Добавить"),
        TabItem(Routes.SETTINGS, "Настройки")
    )

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val leaveAdd: () -> Unit = {
        navController.navigate(Routes.DOWNLOADS) {
            popUpTo(Routes.ADD) {
                inclusive = true
            }
            launchSingleTop = true
        }
    }

    LaunchedEffect(pendingAdd?.id) {
        if (pendingAdd != null) {
            navigateToTab(Routes.ADD)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (currentRoute != Routes.DETAIL) {
                NavigationBar(
                    containerColor = PocketColors.NavBackground
                ) {
                    tabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateToTab(tab.route) },
                            icon = {
                                val icon = when (tab.route) {
                                    Routes.DOWNLOADS -> Icons.Filled.Download
                                    Routes.ADD -> Icons.Filled.Add
                                    else -> Icons.Filled.Settings
                                }
                                Icon(icon, contentDescription = tab.label)
                            },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.DOWNLOADS,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            composable(Routes.DOWNLOADS) {
                DownloadsScreen(
                    onAddClick = {
                        navigateToTab(Routes.ADD)
                    },
                    onOpenSettings = {
                        navigateToTab(Routes.SETTINGS)
                    },
                    onOpenDetails = { hash ->
                        navController.navigate(Routes.detail(hash))
                    }
                )
            }
            composable(Routes.ADD) {
                AddTorrentScreen(
                    onBack = leaveAdd,
                    onDone = leaveAdd,
                    pendingAdd = pendingAdd,
                    onPendingAddConsumed = onAddConsumed
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen()
            }
            composable(
                route = Routes.DETAIL,
                arguments = listOf(
                    navArgument("infoHash") {
                        type = NavType.StringType
                    }
                )
            ) { entry ->
                DetailScreen(
                    infoHash = entry.arguments
                        ?.getString("infoHash")
                        .orEmpty(),
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
