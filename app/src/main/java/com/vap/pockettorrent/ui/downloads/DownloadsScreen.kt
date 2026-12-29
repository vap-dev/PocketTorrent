package com.vap.pockettorrent.ui.downloads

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vap.pockettorrent.p2p.model.SessionStatsUi
import com.vap.pockettorrent.p2p.model.TorrentStateUi
import com.vap.pockettorrent.p2p.model.TorrentUiStatus
import com.vap.pockettorrent.ui.format.Formatters
import com.vap.pockettorrent.ui.theme.PocketColors

private val ACTIVE_STATUSES = setOf(
    TorrentUiStatus.DOWNLOADING,
    TorrentUiStatus.CHECKING,
    TorrentUiStatus.SEEDING
)

@Composable
fun DownloadsScreen(
    onAddClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDetails: (String) -> Unit,
    viewModel: DownloadsViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    var torrentToDelete by remember { mutableStateOf<TorrentStateUi?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            DownloadsTopBar(
                networkLabel = state.networkLabel,
                onOpenSettings = onOpenSettings
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddClick,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Добавить торрент"
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            StatsRow(state.stats)
            FilterRow(
                selected = state.filter,
                onSelect = { viewModel.onEvent(DownloadsEvent.SetFilter(it)) }
            )

            when {
                state.isLoading -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                state.torrents.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyDownloads(onAddClick = onAddClick)
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = 96.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            items = state.torrents,
                            key = { it.infoHash }
                        ) { torrent ->
                            TorrentCard(
                                torrent = torrent,
                                onClick = { onOpenDetails(torrent.infoHash) },
                                onPause = {
                                    viewModel.onEvent(
                                        DownloadsEvent.Pause(torrent.infoHash)
                                    )
                                },
                                onResume = {
                                    viewModel.onEvent(
                                        DownloadsEvent.Resume(torrent.infoHash)
                                    )
                                },
                                onRecheck = {
                                    viewModel.onEvent(
                                        DownloadsEvent.Recheck(torrent.infoHash)
                                    )
                                },
                                onDeleteRequest = { torrentToDelete = torrent }
                            )
                        }
                    }
                }
            }
        }
    }

    torrentToDelete?.let { torrent ->
        DeleteTorrentDialog(
            torrentName = torrent.name,
            onDismiss = { torrentToDelete = null },
            onDeleteOnly = {
                viewModel.onEvent(
                    DownloadsEvent.Delete(torrent.infoHash, deleteFiles = false)
                )
                torrentToDelete = null
            },
            onDeleteFiles = {
                viewModel.onEvent(
                    DownloadsEvent.Delete(torrent.infoHash, deleteFiles = true)
                )
                torrentToDelete = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DownloadsTopBar(
    networkLabel: String,
    onOpenSettings: () -> Unit
) {
    TopAppBar(
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Download,
                    contentDescription = "PocketTorrent",
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "PocketTorrent",
                    style = MaterialTheme.typography.titleLarge
                )
            }
        },
        actions = {
            TextButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = if (networkLabel == "Нет сети") {
                        Icons.Filled.WifiOff
                    } else {
                        Icons.Filled.Wifi
                    },
                    contentDescription = "Сеть: $networkLabel",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = networkLabel,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background
        )
    )
}

@Composable
private fun StatsRow(stats: SessionStatsUi) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            StatValue(
                icon = Icons.Filled.ArrowDownward,
                contentDescription = "Скорость загрузки",
                value = Formatters.formatSpeed(stats.downloadRate),
                tint = PocketColors.Accent
            )
            StatValue(
                icon = Icons.Filled.ArrowUpward,
                contentDescription = "Скорость отдачи",
                value = Formatters.formatSpeed(stats.uploadRate),
                tint = PocketColors.Green
            )
            Text(
                text = "Раздач: ${stats.totalCount}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StatValue(
    icon: ImageVector,
    contentDescription: String,
    value: String,
    tint: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun FilterRow(
    selected: DownloadsFilter,
    onSelect: (DownloadsFilter) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        DownloadsFilter.entries.forEach { filter ->
            FilterChip(
                selected = selected == filter,
                onClick = { onSelect(filter) },
                label = { Text(filterLabel(filter)) }
            )
        }
    }
}

@Composable
private fun TorrentCard(
    torrent: TorrentStateUi,
    onClick: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRecheck: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val isActive = torrent.status in ACTIVE_STATUSES

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = torrent.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = statusLabel(torrent.status),
                        style = MaterialTheme.typography.labelMedium,
                        color = statusColor(torrent.status)
                    )
                }

                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "Меню торрента"
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(if (isActive) "Пауза" else "Возобновить")
                            },
                            onClick = {
                                menuExpanded = false
                                if (isActive) onPause() else onResume()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Пересчитать хэш") },
                            onClick = {
                                menuExpanded = false
                                onRecheck()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Удалить…") },
                            onClick = {
                                menuExpanded = false
                                onDeleteRequest()
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { torrent.progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
            )

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${Formatters.formatBytes(torrent.downloadedBytes)} / " +
                        Formatters.formatBytes(torrent.totalBytes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = Formatters.formatPercent(torrent.progress),
                    style = MaterialTheme.typography.labelMedium
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "↓ ${Formatters.formatSpeed(torrent.downloadRate)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = PocketColors.Accent
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "↑ ${Formatters.formatSpeed(torrent.uploadRate)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = PocketColors.Green
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "ETA: ${Formatters.formatEta(torrent.etaSeconds)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Пиры: ${torrent.peers}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EmptyDownloads(onAddClick: () -> Unit) {
    Column(
        modifier = Modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Download,
            contentDescription = "Нет загрузок",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Нет загрузок",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onAddClick) {
            Text("Добавить торрент")
        }
    }
}

@Composable
private fun DeleteTorrentDialog(
    torrentName: String,
    onDismiss: () -> Unit,
    onDeleteOnly: () -> Unit,
    onDeleteFiles: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Удалить торрент?") },
        text = {
            Column {
                Text(
                    text = torrentName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Выберите, что сделать с задачей.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = onDeleteOnly,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 0.dp)
                ) {
                    Text("Удалить только задачу")
                }
                TextButton(
                    onClick = onDeleteFiles,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 0.dp)
                ) {
                    Text(
                        text = "Удалить задачу и скачанные файлы",
                        color = PocketColors.Danger
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    )
}

private fun filterLabel(filter: DownloadsFilter): String = when (filter) {
    DownloadsFilter.ALL -> "Все"
    DownloadsFilter.DOWNLOADING -> "Загрузки"
    DownloadsFilter.COMPLETED -> "Завершённые"
}

private fun statusLabel(status: TorrentUiStatus): String = when (status) {
    TorrentUiStatus.DOWNLOADING -> "Загрузка"
    TorrentUiStatus.SEEDING -> "Раздача"
    TorrentUiStatus.PAUSED -> "Пауза"
    TorrentUiStatus.WAITING_WIFI -> "Ожидание Wi-Fi"
    TorrentUiStatus.WAITING_BATTERY -> "Ожидание зарядки"
    TorrentUiStatus.CHECKING -> "Проверка"
    TorrentUiStatus.COMPLETED -> "Завершено"
    TorrentUiStatus.ERROR -> "Ошибка"
}

private fun statusColor(status: TorrentUiStatus): Color = when (status) {
    TorrentUiStatus.DOWNLOADING -> PocketColors.Accent
    TorrentUiStatus.SEEDING -> PocketColors.Green
    TorrentUiStatus.PAUSED -> PocketColors.TextMuted
    TorrentUiStatus.WAITING_WIFI -> PocketColors.Yellow
    TorrentUiStatus.WAITING_BATTERY -> PocketColors.Yellow
    TorrentUiStatus.CHECKING -> PocketColors.Yellow
    TorrentUiStatus.COMPLETED -> PocketColors.Green
    TorrentUiStatus.ERROR -> PocketColors.Danger
}
