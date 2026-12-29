package com.vap.pockettorrent.ui.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.vap.pockettorrent.BuildConfig
import com.vap.pockettorrent.ui.add.AddTorrentScreen
import com.vap.pockettorrent.ui.downloads.DownloadsScreen
import com.vap.pockettorrent.ui.theme.PocketColors

object Routes {
    const val DOWNLOADS = "downloads"
    const val ADD = "add"
    const val NEW_TORRENT = "new_torrent"
    const val SETTINGS = "settings"
    const val DETAIL = "detail/{infoHash}"

    fun detail(infoHash: String) = "detail/$infoHash"
}

private data class TabItem(
    val route: String,
    val label: String
)

@Composable
fun AppNavHost() {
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

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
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
                        navController.navigate(Routes.NEW_TORRENT)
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
                    onBack = { navigateToTab(Routes.DOWNLOADS) },
                    onDone = { navigateToTab(Routes.DOWNLOADS) }
                )
            }
            composable(Routes.NEW_TORRENT) {
                AddTorrentScreen(
                    onBack = { navigateToTab(Routes.DOWNLOADS) },
                    onDone = { navigateToTab(Routes.DOWNLOADS) }
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen()
            }
            composable(Routes.DETAIL) {
                PlaceholderScreen(
                    title = "Детали раздачи",
                    subtitle = "Экран деталей появится в итерации 5"
                )
            }
        }
    }
}

@Composable
private fun PlaceholderScreen(title: String, subtitle: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PocketColors.Background)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = PocketColors.TextPrimary
        )
        Box(modifier = Modifier.padding(top = 8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = PocketColors.TextSecondary
        )
    }
}

@Composable
private fun SettingsScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PocketColors.Background)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Настройки",
            style = MaterialTheme.typography.titleLarge,
            color = PocketColors.TextPrimary
        )
        Box(modifier = Modifier.padding(top = 8.dp))
        Text(
            text = "Настройки появятся в итерации 6",
            style = MaterialTheme.typography.bodyMedium,
            color = PocketColors.TextSecondary
        )
        Box(modifier = Modifier.padding(top = 32.dp))
        Text(
            text = "PocketTorrent",
            style = MaterialTheme.typography.bodyLarge,
            color = PocketColors.TextPrimary
        )
        Box(modifier = Modifier.padding(top = 4.dp))
        Text(
            text = "Версия ${BuildConfig.VERSION_NAME} (сборка ${BuildConfig.VERSION_CODE})",
            style = MaterialTheme.typography.bodyMedium,
            color = PocketColors.TextSecondary
        )
        Box(modifier = Modifier.padding(top = 4.dp))
        Text(
            text = "Сборка от ${BuildConfig.BUILD_TIME}",
            style = MaterialTheme.typography.bodyMedium,
            color = PocketColors.TextSecondary
        )
    }
}
