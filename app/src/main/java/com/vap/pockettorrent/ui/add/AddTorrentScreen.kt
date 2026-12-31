package com.vap.pockettorrent.ui.add

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vap.pockettorrent.R
import com.vap.pockettorrent.p2p.model.PreviewFile
import com.vap.pockettorrent.p2p.model.PreviewState
import com.vap.pockettorrent.ui.format.Formatters
import com.vap.pockettorrent.ui.intent.IncomingAddKind
import com.vap.pockettorrent.ui.intent.IncomingAddRequest
import com.vap.pockettorrent.ui.theme.PocketColors
import kotlinx.coroutines.flow.collect

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTorrentScreen(
    onBack: () -> Unit,
    onDone: () -> Unit,
    pendingAdd: IncomingAddRequest? = null,
    onPendingAddConsumed: (Long) -> Unit = {},
    viewModel: AddTorrentViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val submitting by viewModel.isSubmitting.collectAsState()
    var input by rememberSaveable { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.onEvent(AddTorrentEvent.PickTorrentFile(uri))
        }
    }

    val leave: () -> Unit = {
        if (!submitting) {
            viewModel.cancelPreview()
            onBack()
        }
    }

    BackHandler(onBack = leave)

    LaunchedEffect(viewModel) {
        viewModel.completed.collect { onDone() }
    }

    LaunchedEffect(pendingAdd?.id) {
        val request = pendingAdd ?: return@LaunchedEffect
        when (val kind = request.kind) {
            is IncomingAddKind.Magnet ->
                viewModel.onEvent(AddTorrentEvent.SubmitLink(kind.uri))

            is IncomingAddKind.TorrentFile ->
                viewModel.onEvent(AddTorrentEvent.PickTorrentFile(Uri.parse(kind.uri)))
        }
        onPendingAddConsumed(request.id)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AddTorrentTopBar(
                onBack = leave
            )
        }
    ) { padding ->
        when (val preview = state.preview) {
            PreviewState.Idle -> {
                SourceContent(
                    input = input,
                    onInputChange = { input = it },
                    onSubmit = {
                        viewModel.onEvent(AddTorrentEvent.SubmitLink(input))
                    },
                    onPickFile = { picker.launch(TORRENT_MIME_TYPES) },
                    error = null,
                    modifier = Modifier.padding(padding)
                )
            }

            PreviewState.LoadingMetadata -> {
                MetadataLoading(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                )
            }

            is PreviewState.Error -> {
                SourceContent(
                    input = input,
                    onInputChange = { input = it },
                    onSubmit = {
                        viewModel.onEvent(AddTorrentEvent.SubmitLink(input))
                    },
                    onPickFile = { picker.launch(TORRENT_MIME_TYPES) },
                    error = preview,
                    onRetry = {
                        viewModel.onEvent(AddTorrentEvent.Retry)
                    },
                    modifier = Modifier.padding(padding)
                )
            }

            is PreviewState.Ready -> {
                PreviewContent(
                    state = state,
                    ready = preview,
                    submitting = submitting,
                    onToggleFile = { index ->
                        viewModel.onEvent(AddTorrentEvent.ToggleFile(index))
                    },
                    onStart = {
                        viewModel.onEvent(AddTorrentEvent.Start)
                    },
                    modifier = Modifier.padding(padding)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddTorrentTopBar(onBack: () -> Unit) {
    TopAppBar(
        title = {
            Text(text = stringResource(R.string.add_title))
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.add_back)
                )
            }
        },
        actions = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = stringResource(R.string.add_step),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground,
            navigationIconContentColor = MaterialTheme.colorScheme.onBackground
        )
    )
}

@Composable
private fun SourceContent(
    input: String,
    onInputChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onPickFile: () -> Unit,
    error: PreviewState.Error?,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (error != null) {
            AddErrorCard(
                message = error.message,
                retryable = error.retryable,
                onRetry = onRetry
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.add_source_title),
                    style = MaterialTheme.typography.titleMedium
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = onInputChange,
                    label = { Text(stringResource(R.string.add_input_label)) },
                    placeholder = { Text(stringResource(R.string.add_input_placeholder)) },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onSubmit,
                        enabled = input.isNotBlank(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.add_preview_action))
                    }
                    OutlinedButton(
                        onClick = onPickFile,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.add_pick_file))
                    }
                }
            }
        }
    }
}

@Composable
private fun AddErrorCard(
    message: String,
    retryable: Boolean,
    onRetry: (() -> Unit)?
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            if (retryable && onRetry != null) {
                Button(onClick = onRetry) {
                    Text(stringResource(R.string.add_retry))
                }
            }
        }
    }
}

@Composable
private fun MetadataLoading(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CircularProgressIndicator()
            Text(
                text = stringResource(R.string.add_loading),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
    }
}

@Composable
private fun PreviewContent(
    state: AddTorrentUiState,
    ready: PreviewState.Ready,
    submitting: Boolean,
    onToggleFile: (Int) -> Unit,
    onStart: () -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedBytes = AddTorrentValidation.selectedBytes(ready, state.selectedFiles)
    val noFiles = ready.files.none { state.selectedFiles[it.index] == true }
    val notEnoughSpace = selectedBytes > ready.freeSpaceBytes

    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "summary") {
                SummaryCard(ready)
            }
            item(key = "folder") {
                FolderCard(state.savePath)
            }
            item(key = "files-header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.add_files_title),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = stringResource(
                            R.string.add_selected_size,
                            Formatters.formatBytes(selectedBytes)
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(
                items = ready.files,
                key = { it.index }
            ) { file ->
                FileRow(
                    file = file,
                    selected = state.selectedFiles[file.index] == true,
                    onToggle = { onToggleFile(file.index) }
                )
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.background,
            tonalElevation = 2.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (noFiles) {
                    Text(
                        text = stringResource(R.string.add_no_files),
                        style = MaterialTheme.typography.bodySmall,
                        color = PocketColors.Danger
                    )
                } else if (notEnoughSpace) {
                    Text(
                        text = stringResource(R.string.add_not_enough_space),
                        style = MaterialTheme.typography.bodySmall,
                        color = PocketColors.Danger
                    )
                }
                Button(
                    onClick = onStart,
                    enabled = state.canStart && !submitting,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (submitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(stringResource(R.string.add_start))
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(ready: PreviewState.Ready) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = ready.name.ifBlank { stringResource(R.string.add_title) },
                style = MaterialTheme.typography.titleLarge,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.add_size, Formatters.formatBytes(ready.totalSize)),
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = stringResource(R.string.add_files_count, ready.files.size),
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = stringResource(
                    R.string.add_free_space,
                    Formatters.formatBytes(ready.freeSpaceBytes)
                ),
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = stringResource(
                    R.string.add_seeds_peers,
                    ready.seeds,
                    ready.peers
                ),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun FolderCard(savePath: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.add_folder_title),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = savePath,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.add_folder_subtitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun FileRow(
    file: PreviewFile,
    selected: Boolean,
    onToggle: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Switch(
                checked = selected,
                onCheckedChange = { onToggle() },
                modifier = Modifier.height(48.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.path,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = Formatters.formatBytes(file.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private val TORRENT_MIME_TYPES = arrayOf(
    "application/x-bittorrent",
    "application/octet-stream"
)
