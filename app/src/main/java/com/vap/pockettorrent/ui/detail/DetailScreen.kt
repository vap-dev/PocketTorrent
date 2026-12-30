package com.vap.pockettorrent.ui.detail

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vap.pockettorrent.p2p.PauseReasonRules
import com.vap.pockettorrent.p2p.model.FilePriorityUi
import com.vap.pockettorrent.p2p.model.FileStateUi
import com.vap.pockettorrent.p2p.model.PauseReason
import com.vap.pockettorrent.p2p.model.PeerUi
import com.vap.pockettorrent.p2p.model.TorrentDetailUi
import com.vap.pockettorrent.p2p.model.TorrentUiStatus
import com.vap.pockettorrent.p2p.model.TrackerUi
import com.vap.pockettorrent.ui.format.Formatters
import com.vap.pockettorrent.ui.format.TorrentStatusText
import com.vap.pockettorrent.ui.theme.PocketColors
import kotlinx.coroutines.flow.collect
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    infoHash: String,
    onBack: () -> Unit,
    viewModel: DetailViewModel = viewModel(
        factory = DetailViewModel.factory(infoHash)
    )
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var menuExpanded by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showFileChoice by remember { mutableStateOf(false) }
    var showFolderBrowser by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is DetailEffect.CopyText -> {
                    clipboard.setText(AnnotatedString(effect.text))
                    Toast.makeText(
                        context,
                        "InfoHash скопирован",
                        Toast.LENGTH_SHORT
                    ).show()
                }

                is DetailEffect.Message ->
                    Toast.makeText(context, effect.text, Toast.LENGTH_SHORT).show()

                DetailEffect.Close -> onBack()
            }
        }
    }

    val openFile: (Int) -> Unit = { fileIndex ->
        val uri = viewModel.openFile(fileIndex)
        if (uri == Uri.EMPTY) {
            Toast.makeText(
                context,
                DetailRules.FILE_NOT_READY_HINT,
                Toast.LENGTH_SHORT
            ).show()
        } else {
            launchFile(context, uri)
        }
    }

    val openFolder: () -> Unit = { showFolderBrowser = true }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Детали раздачи") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Назад"
                        )
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "Меню раздачи"
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Пересчитать хэш") },
                                onClick = {
                                    menuExpanded = false
                                    viewModel.onEvent(DetailEvent.Recheck)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Открыть папку") },
                                onClick = {
                                    menuExpanded = false
                                    openFolder()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Удалить") },
                                onClick = {
                                    menuExpanded = false
                                    showDeleteDialog = true
                                }
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(
                selectedTabIndex = state.tab.ordinal,
                containerColor = MaterialTheme.colorScheme.background
            ) {
                DetailTab.entries.forEach { tab ->
                    Tab(
                        selected = state.tab == tab,
                        onClick = {
                            viewModel.onEvent(DetailEvent.SelectTab(tab))
                        },
                        text = { Text(tabLabel(tab)) }
                    )
                }
            }

            val detail = state.detail
            when {
                detail == null && state.error != null -> {
                    CenterMessage(
                        message = state.error.orEmpty(),
                        actionLabel = "Назад",
                        onAction = onBack
                    )
                }

                detail == null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                state.tab == DetailTab.OVERVIEW -> OverviewTab(
                    detail = detail,
                    onResume = { viewModel.onEvent(DetailEvent.Resume) },
                    onRecheck = { viewModel.onEvent(DetailEvent.Recheck) },
                    onCopyHash = { viewModel.onEvent(DetailEvent.CopyHash) },
                    onOpenClick = {
                        when (val action =
                            DetailRules.openDecision(detail).action) {
                            is OpenAction.OpenFile -> openFile(action.fileIndex)
                            is OpenAction.Choose -> showFileChoice = true
                            OpenAction.Disabled -> Unit
                        }
                    },
                    onAllFiles = {
                        viewModel.onEvent(
                            DetailEvent.SelectTab(DetailTab.FILES)
                        )
                    }
                )

                state.tab == DetailTab.FILES -> FilesTab(
                    files = detail.files,
                    onSetPriority = { index, priority ->
                        viewModel.onEvent(
                            DetailEvent.SetFilePriority(index, priority)
                        )
                    },
                    onOpenFile = openFile
                )

                else -> TrackersTab(
                    trackers = detail.trackers,
                    peers = detail.peersList,
                    onAddTracker = { url ->
                        viewModel.onEvent(DetailEvent.AddTracker(url))
                    }
                )
            }
        }
    }

    if (showFileChoice && state.detail != null) {
        OpenChoiceDialog(
            detail = state.detail!!,
            onOpenFile = { index ->
                showFileChoice = false
                openFile(index)
            },
            onOpenFolder = {
                showFileChoice = false
                openFolder()
            },
            onDismiss = { showFileChoice = false }
        )
    }

    if (showFolderBrowser && state.detail != null) {
        FolderBrowserDialog(
            rootPath = state.detail!!.savePath,
            files = state.detail!!.files,
            onOpenFile = { index ->
                showFolderBrowser = false
                openFile(index)
            },
            onDismiss = { showFolderBrowser = false }
        )
    }

    if (showDeleteDialog && state.detail != null) {
        DeleteTorrentDialog(
            name = state.detail!!.state.name,
            onDismiss = { showDeleteDialog = false },
            onDeleteOnly = {
                showDeleteDialog = false
                viewModel.onEvent(DetailEvent.Delete(deleteFiles = false))
            },
            onDeleteFiles = {
                showDeleteDialog = false
                viewModel.onEvent(DetailEvent.Delete(deleteFiles = true))
            }
        )
    }
}

@Composable
private fun OverviewTab(
    detail: TorrentDetailUi,
    onResume: () -> Unit,
    onRecheck: () -> Unit,
    onCopyHash: () -> Unit,
    onOpenClick: () -> Unit,
    onAllFiles: () -> Unit
) {
    val state = detail.state
    val decision = DetailRules.openDecision(detail)
    val canResume = state.status == TorrentUiStatus.PAUSED &&
        PauseReasonRules.canResume(state.pauseReason, PauseReason.USER)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            DetailCard {
                Text(
                    text = "Статус: ${TorrentStatusText.statusLabel(state.status)}",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Причина паузы: " +
                        TorrentStatusText.pauseReasonLabel(state.pauseReason),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatCard(
                    modifier = Modifier.weight(1f),
                    title = "Ratio",
                    value = Formatters.formatRatio(detail.ratio)
                )
                StatCard(
                    modifier = Modifier.weight(1f),
                    title = "Сиды",
                    value = DetailRules.connectedTotalText(
                        detail.seedsConnected,
                        detail.seedsTotal
                    ),
                    caption = "подключено (всего)"
                )
                StatCard(
                    modifier = Modifier.weight(1f),
                    title = "Пиры",
                    value = DetailRules.connectedTotalText(
                        detail.peersConnected,
                        detail.peersTotal
                    ),
                    caption = "подключено (всего)"
                )
            }
        }

        item {
            DetailCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "InfoHash",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = detail.infoHash,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onCopyHash) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "Копировать InfoHash"
                        )
                    }
                }
            }
        }

        item {
            DetailCard {
                InfoRow("Путь сохранения", detail.savePath)
                InfoRow(
                    "Время загрузки",
                    Formatters.formatEta(detail.totalTimeMs / 1000L)
                )
                InfoRow(
                    "ETA",
                    Formatters.formatEta(state.etaSeconds)
                )
                TextButton(onClick = onRecheck) {
                    Text("Recheck")
                }
            }
        }

        item {
            DetailCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Прогресс файлов",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = Formatters.formatPercent(state.progress),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { state.progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                )
                if (detail.files.isEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Файлы ещё не получены",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                detail.files.take(5).forEach { file ->
                    Spacer(modifier = Modifier.height(8.dp))
                    CompactFileProgress(file)
                }
                if (detail.files.size > 5) {
                    TextButton(onClick = onAllFiles) {
                        Text("Все файлы (${detail.files.size})")
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (canResume) {
                    OutlinedButton(onClick = onResume) {
                        Text("Возобновить")
                    }
                }
                Button(
                    onClick = onOpenClick,
                    enabled = decision.enabled,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Открыть")
                }
            }
            if (!decision.enabled) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = decision.hint ?: DetailRules.FILE_NOT_READY_HINT,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun FilesTab(
    files: List<FileStateUi>,
    onSetPriority: (Int, FilePriorityUi) -> Unit,
    onOpenFile: (Int) -> Unit
) {
    if (files.isEmpty()) {
        CenterMessage("Файлы ещё не получены")
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(files, key = { it.index }) { file ->
            FileRow(
                file = file,
                onSetPriority = { priority ->
                    onSetPriority(file.index, priority)
                },
                onOpen = { onOpenFile(file.index) }
            )
        }
    }
}

@Composable
private fun FileRow(
    file: FileStateUi,
    onSetPriority: (FilePriorityUi) -> Unit,
    onOpen: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val complete = DetailRules.run { file.isComplete() }
    val openable = complete && file.openable

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = file.path,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { file.progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${Formatters.formatBytes(file.downloadedBytes)} / " +
                            Formatters.formatBytes(file.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = Formatters.formatPercent(file.progress),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                Box {
                    TextButton(onClick = { menuExpanded = true }) {
                        Text(DetailRules.priorityLabel(file.priority))
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        FilePriorityUi.entries.forEach { priority ->
                            DropdownMenuItem(
                                text = {
                                    Text(DetailRules.priorityLabel(priority))
                                },
                                onClick = {
                                    menuExpanded = false
                                    onSetPriority(priority)
                                }
                            )
                        }
                    }
                }
                TextButton(
                    onClick = onOpen,
                    enabled = openable
                ) {
                    Text("Открыть")
                }
            }
            if (!openable) {
                Text(
                    text = DetailRules.FILE_NOT_READY_HINT,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TrackersTab(
    trackers: List<TrackerUi>,
    peers: List<PeerUi>,
    onAddTracker: (String) -> Unit
) {
    var trackerInput by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = "Трекеры",
                style = MaterialTheme.typography.titleMedium
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = trackerInput,
                    onValueChange = { trackerInput = it },
                    modifier = Modifier.weight(1f),
                    label = { Text("Новый трекер") },
                    singleLine = true
                )
                Button(
                    onClick = {
                        val url = trackerInput.trim()
                        onAddTracker(url)
                        trackerInput = ""
                    },
                    enabled = trackerInput.isNotBlank()
                ) {
                    Text("Добавить")
                }
            }
        }
        if (trackers.isEmpty()) {
            item {
                Text(
                    text = "Трекеры не заданы",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(trackers, key = { it.url }) { tracker ->
            TrackerRow(tracker)
        }
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Активные пиры",
                style = MaterialTheme.typography.titleMedium
            )
        }
        if (peers.isEmpty()) {
            item {
                Text(
                    text = "Нет активных пиров",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(peers, key = { it.endpoint }) { peer ->
            PeerRow(peer)
        }
    }
}

@Composable
private fun TrackerRow(tracker: TrackerUi) {
    DetailCard {
        Text(
            text = tracker.url,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = DetailRules.trackerStatusLabel(tracker.status),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Пиры: ${tracker.peers}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (!tracker.message.isNullOrBlank()) {
            Text(
                text = tracker.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PeerRow(peer: PeerUi) {
    DetailCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = peer.endpoint,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = Formatters.formatPercent(peer.progress),
                style = MaterialTheme.typography.labelMedium
            )
        }
        if (peer.client.isNotBlank()) {
            Text(
                text = peer.client,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = "↓ ${Formatters.formatSpeed(peer.downloadRate)}  " +
                "↑ ${Formatters.formatSpeed(peer.uploadRate)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun DetailCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            content()
        }
    }
}

@Composable
private fun StatCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    caption: String? = null
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium
            )
            if (caption != null) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Text(
        text = value.ifBlank { "—" },
        style = MaterialTheme.typography.bodyMedium
    )
    Spacer(modifier = Modifier.height(8.dp))
}

@Composable
private fun CompactFileProgress(file: FileStateUi) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = file.path,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = Formatters.formatPercent(file.progress),
                style = MaterialTheme.typography.labelSmall
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        LinearProgressIndicator(
            progress = { file.progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
        )
    }
}

@Composable
private fun FolderBrowserDialog(
    rootPath: String,
    files: List<FileStateUi>,
    onOpenFile: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var currentPath by rememberSaveable(rootPath) {
        mutableStateOf(rootPath)
    }
    val root = remember(rootPath) { File(rootPath) }
    val current = remember(currentPath) { File(currentPath) }
    val fileByPath = remember(files, rootPath) {
        files.associateBy { File(rootPath, it.path).absolutePath }
    }
    val entries = remember(currentPath) {
        current.listFiles()
            ?.sortedWith(
                compareBy<File> { !it.isDirectory }
                    .thenBy { it.name.lowercase() }
            )
            ?: emptyList()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Папка") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = current.absolutePath.ifBlank { rootPath },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (current.absolutePath != root.absolutePath &&
                    current.parentFile != null
                ) {
                    TextButton(
                        onClick = {
                            currentPath = current.parentFile?.absolutePath
                                ?: rootPath
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Наверх")
                    }
                }
                if (!current.isDirectory) {
                    Text(
                        text = "Папка недоступна",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (entries.isEmpty()) {
                    Text(
                        text = "Папка пуста",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                entries.forEach { entry ->
                    if (entry.isDirectory) {
                        TextButton(
                            onClick = { currentPath = entry.absolutePath },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Папка: ${entry.name}",
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        val file = fileByPath[entry.absolutePath]
                        val complete = file != null &&
                            DetailRules.run { file.isComplete() }
                        TextButton(
                            onClick = { file?.let { onOpenFile(it.index) } },
                            enabled = file != null &&
                                file.openable &&
                                complete,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = entry.name,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Закрыть")
            }
        }
    )
}

@Composable
private fun OpenChoiceDialog(
    detail: TorrentDetailUi,
    onOpenFile: (Int) -> Unit,
    onOpenFolder: () -> Unit,
    onDismiss: () -> Unit
) {
    val completed = detail.files.filter {
        it.openable && DetailRules.run { it.isComplete() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Открыть") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                if (completed.isEmpty()) {
                    Text(
                        text = "Завершённых файлов нет",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                completed.forEach { file ->
                    TextButton(
                        onClick = { onOpenFile(file.index) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = file.path,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                TextButton(
                    onClick = onOpenFolder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Открыть папку")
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

@Composable
private fun DeleteTorrentDialog(
    name: String,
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
                    text = name,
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
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Удалить только задачу")
                }
                TextButton(
                    onClick = onDeleteFiles,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Удалить задачу и файлы")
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

@Composable
private fun CenterMessage(
    message: String,
    actionLabel: String? = null,
    onAction: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (actionLabel != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Button(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}

private fun tabLabel(tab: DetailTab): String = when (tab) {
    DetailTab.OVERVIEW -> "Обзор"
    DetailTab.FILES -> "Файлы"
    DetailTab.TRACKERS -> "Трекеры"
}

private fun launchFile(context: Context, uri: Uri) {
    val mime = context.contentResolver.getType(uri) ?: "*/*"
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, mime)
        clipData = ClipData.newRawUri("", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "Открыть файл"))
    }.onFailure {
        Toast.makeText(
            context,
            "Не удалось открыть файл",
            Toast.LENGTH_SHORT
        ).show()
    }
}
