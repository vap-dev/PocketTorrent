package com.vap.pockettorrent.ui.add

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.OpenableColumns
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vap.pockettorrent.App
import com.vap.pockettorrent.R
import com.vap.pockettorrent.data.prefs.UserSettings
import com.vap.pockettorrent.p2p.model.FilePriorityUi
import com.vap.pockettorrent.p2p.model.PreviewState
import com.vap.pockettorrent.p2p.model.TorrentUiStatus
import com.vap.pockettorrent.service.TorrentForegroundService
import com.vap.pockettorrent.storage.DownloadPathRules
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

data class AddTorrentUiState(
    val source: AddSource = AddSource.Empty,
    val preview: PreviewState = PreviewState.Idle,
    val selectedFiles: Map<Int, Boolean> = emptyMap(),
    val selectedPriorities: Map<Int, FilePriorityUi> = emptyMap(),
    val savePath: String = "",
    val canStart: Boolean = false
)

sealed interface AddSource {
    data object Empty : AddSource
    data class Magnet(val uri: String) : AddSource
    data class TorrentFile(val bytes: ByteArray, val name: String) : AddSource
}

sealed interface AddTorrentEvent {
    data class SubmitLink(val input: String) : AddTorrentEvent
    data class PickTorrentFile(val uri: Uri) : AddTorrentEvent
    data class ToggleFile(val index: Int) : AddTorrentEvent
    data object Start : AddTorrentEvent
    data object Retry : AddTorrentEvent
}

/**
 * CONTRACTS.md 13.2.
 *
 * Предпросмотр является источником истины движка. ViewModel хранит только
 * выбор файлов и локальное состояние чтения/скачивания .torrent.
 */
class AddTorrentViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as App
    private val engine = app.container.torrentEngine
    private val settingsRepository = app.container.settingsRepository

    private val _uiState = MutableStateFlow(
        AddTorrentUiState(savePath = resolveSaveDir(UserSettings()).absolutePath)
    )
    val uiState: StateFlow<AddTorrentUiState> = _uiState.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _completed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val completed: SharedFlow<Unit> = _completed.asSharedFlow()

    private var sourceJob: Job? = null
    private var requestId = 0
    private var localLoading = false
    private var lastInput: String? = null

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                updateDefaultSavePath(settings)
            }
        }
        viewModelScope.launch {
            engine.preview.collect { preview ->
                // Во время скачивания URL/чтения SAF-файла движок ещё ничего
                // не знает, поэтому его Idle не должен гасить наш Loading.
                if (preview is PreviewState.Idle &&
                    (localLoading || _isSubmitting.value)
                ) {
                    return@collect
                }
                onEnginePreview(preview)
            }
        }
    }

    fun onEvent(event: AddTorrentEvent) {
        when (event) {
            is AddTorrentEvent.SubmitLink -> submitLink(event.input)
            is AddTorrentEvent.PickTorrentFile -> readTorrentFile(event.uri)
            is AddTorrentEvent.ToggleFile -> toggleFile(event.index)
            AddTorrentEvent.Start -> startDownload()
            AddTorrentEvent.Retry -> retry()
        }
    }

    /** Вызывается при уходе с экрана: незавершённый предпросмотр не должен жить дальше. */
    fun cancelPreview() {
        requestId++
        sourceJob?.cancel()
        sourceJob = null
        localLoading = false
        val ready = _uiState.value.preview as? PreviewState.Ready
        if (ready != null) engine.cancelPreview(ready.infoHash)
        _uiState.update {
            it.copy(
                preview = PreviewState.Idle,
                selectedFiles = emptyMap(),
                selectedPriorities = emptyMap(),
                canStart = false
            )
        }
    }

    override fun onCleared() {
        val ready = _uiState.value.preview as? PreviewState.Ready
        if (ready != null) engine.cancelPreview(ready.infoHash)
        super.onCleared()
    }

    private fun submitLink(input: String) {
        val value = input.trim()
        val error = AddTorrentValidation.validateLink(value)
        if (error != null) {
            lastInput = null
            showError(
                message = inputErrorMessage(error),
                retryable = false,
                source = AddSource.Empty
            )
            return
        }

        lastInput = value
        when (AddTorrentValidation.linkKind(value)) {
            AddLinkKind.MAGNET -> startMagnet(value)
            AddLinkKind.TORRENT_URL -> startUrlFetch(value)
            null -> Unit
        }
    }

    private fun startMagnet(uri: String) {
        cancelSourceJob()
        localLoading = true
        val id = ++requestId
        _uiState.update {
            it.copy(
                source = AddSource.Magnet(uri),
                preview = PreviewState.LoadingMetadata,
                selectedFiles = emptyMap(),
                selectedPriorities = emptyMap(),
                canStart = false
            )
        }
        sourceJob = viewModelScope.launch {
            val saveDir = loadCurrentSaveDir()
            if (id != requestId) return@launch
            _uiState.update { it.copy(savePath = saveDir.absolutePath) }
            localLoading = false
            startEngineForExplicitAction()
            engine.addMagnet(uri, saveDir, paused = true)
        }
    }

    private fun startUrlFetch(url: String) {
        cancelSourceJob()
        localLoading = true
        val id = ++requestId
        _uiState.update {
            it.copy(
                source = AddSource.Empty,
                preview = PreviewState.LoadingMetadata,
                selectedFiles = emptyMap(),
                selectedPriorities = emptyMap(),
                canStart = false
            )
        }
        sourceJob = viewModelScope.launch {
            try {
                val saveDir = loadCurrentSaveDir()
                if (id != requestId) return@launch
                saveDir.mkdirs()
                _uiState.update { it.copy(savePath = saveDir.absolutePath) }
                val bytes = fetchTorrent(url)
                if (id != requestId) return@launch
                val name = fileNameFromUrl(url)
                localLoading = false
                _uiState.update {
                    it.copy(
                        source = AddSource.TorrentFile(bytes, name),
                        preview = PreviewState.LoadingMetadata
                    )
                }
                startEngineForExplicitAction()
                engine.addTorrentFile(bytes, saveDir, paused = true)
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                if (id != requestId) return@launch
                localLoading = false
                Log.w(TAG, "Не удалось скачать .torrent по URL", t)
                showError(
                    message = app.getString(
                        if (t is TorrentTooLargeException) {
                            R.string.add_error_file_too_large
                        } else {
                            R.string.add_error_url_download
                        }
                    ),
                    retryable = true,
                    source = AddSource.Empty
                )
            }
        }
    }

    private fun readTorrentFile(uri: Uri) {
        cancelSourceJob()
        localLoading = true
        val id = ++requestId
        lastInput = null
        _uiState.update {
            it.copy(
                source = AddSource.Empty,
                preview = PreviewState.LoadingMetadata,
                selectedFiles = emptyMap(),
                selectedPriorities = emptyMap(),
                canStart = false
            )
        }
        sourceJob = viewModelScope.launch {
            try {
                val saveDir = loadCurrentSaveDir()
                if (id != requestId) return@launch
                saveDir.mkdirs()
                _uiState.update { it.copy(savePath = saveDir.absolutePath) }
                val file = readTorrentBytes(uri)
                if (id != requestId) return@launch
                localLoading = false
                _uiState.update {
                    it.copy(
                        source = AddSource.TorrentFile(file.bytes, file.name),
                        preview = PreviewState.LoadingMetadata
                    )
                }
                startEngineForExplicitAction()
                engine.addTorrentFile(file.bytes, saveDir, paused = true)
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                if (id != requestId) return@launch
                localLoading = false
                Log.w(TAG, "Не удалось прочитать .torrent", t)
                showError(
                    message = app.getString(
                        when (t) {
                            is TorrentTooLargeException -> R.string.add_error_file_too_large
                            is TorrentEmptyException -> R.string.add_error_file_unreadable
                            else -> R.string.add_error_file_unreadable
                        }
                    ),
                    retryable = false,
                    source = AddSource.Empty
                )
            }
        }
    }

    private fun toggleFile(index: Int) {
        val state = _uiState.value
        val ready = state.preview as? PreviewState.Ready ?: return
        val selectedFiles = state.selectedFiles + (index to !(state.selectedFiles[index] ?: false))
        val savePath = state.savePath.ifBlank { ready.savePath }
        _uiState.update {
            it.copy(
                selectedFiles = selectedFiles,
                selectedPriorities = AddTorrentValidation.priorities(ready, selectedFiles),
                canStart = AddTorrentValidation.canStart(ready, selectedFiles, savePath)
            )
        }
    }

    private fun startDownload() {
        val state = _uiState.value
        val ready = state.preview as? PreviewState.Ready ?: return
        if (!state.canStart || _isSubmitting.value) return

        val savePath = state.savePath.ifBlank { ready.savePath }
        if (savePath.isBlank()) return

        val priorities = AddTorrentValidation.priorities(ready, state.selectedFiles)
        _isSubmitting.value = true
        viewModelScope.launch {
            try {
                // Добавление — явное действие пользователя: снимаем запрет
                // автозапуска после «Выхода» и стартуем движок до подтверждения.
                startEngineForExplicitAction()
                engine.confirmPreview(ready.infoHash, priorities, File(savePath))

                val active = withTimeoutOrNull(START_TIMEOUT_MS) {
                    engine.torrents.first { torrents ->
                        torrents.any {
                            it.infoHash == ready.infoHash &&
                                it.status in ACTIVE_STATUSES
                        }
                    }
                } != null

                if (active) {
                    ContextCompat.startForegroundService(
                        app,
                        Intent(app, TorrentForegroundService::class.java)
                    )
                }
                _isSubmitting.value = false
                _uiState.update {
                    it.copy(
                        source = AddSource.Empty,
                        preview = PreviewState.Idle,
                        selectedFiles = emptyMap(),
                        selectedPriorities = emptyMap(),
                        canStart = false
                    )
                }
                _completed.tryEmit(Unit)
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                Log.w(TAG, "Не удалось запустить загрузку", t)
                _isSubmitting.value = false
                showError(
                    message = app.getString(R.string.add_error_start),
                    retryable = true,
                    source = state.source
                )
            }
        }
    }

    private fun retry() {
        val state = _uiState.value
        val error = state.preview as? PreviewState.Error ?: return
        if (!error.retryable) return

        when (val source = state.source) {
            is AddSource.Magnet -> startMagnet(source.uri)
            is AddSource.TorrentFile -> {
                val saveDir = currentSaveDir()
                cancelSourceJob()
                localLoading = false
                requestId++
                _uiState.update {
                    it.copy(
                        preview = PreviewState.LoadingMetadata,
                        selectedFiles = emptyMap(),
                        selectedPriorities = emptyMap(),
                        canStart = false,
                        savePath = saveDir.absolutePath
                    )
                }
                startEngineForExplicitAction()
                engine.addTorrentFile(source.bytes, saveDir, paused = true)
            }
            AddSource.Empty -> lastInput?.let { submitLink(it) }
        }
    }

    /**
     * Явное добавление/возврат из «Выхода»: снимаем запрет автозапуска и
     * стартуем движок. Флаг сохраняется асинхронно, как и в DownloadsViewModel.
     */
    private fun startEngineForExplicitAction() {
        TorrentForegroundService.clearUserStopped()
        engine.start()
        viewModelScope.launch {
            try {
                settingsRepository.setUserStopped(false)
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                Log.w(TAG, "Не удалось снять флаг «Выход»", t)
            }
        }
    }

    private fun onEnginePreview(preview: PreviewState) {
        if (preview is PreviewState.Ready) {
            val selectedFiles = preview.files.associate { it.index to it.selected }
            val savePath = preview.savePath.ifBlank { _uiState.value.savePath }
            _uiState.update {
                it.copy(
                    preview = preview,
                    selectedFiles = selectedFiles,
                    selectedPriorities = AddTorrentValidation.priorities(
                        preview,
                        selectedFiles
                    ),
                    savePath = savePath,
                    canStart = AddTorrentValidation.canStart(
                        preview,
                        selectedFiles,
                        savePath
                    )
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    preview = preview,
                    selectedFiles = emptyMap(),
                    selectedPriorities = emptyMap(),
                    canStart = false
                )
            }
        }
    }

    private fun showError(message: String, retryable: Boolean, source: AddSource) {
        localLoading = false
        _uiState.update {
            it.copy(
                source = source,
                preview = PreviewState.Error(message, retryable),
                selectedFiles = emptyMap(),
                selectedPriorities = emptyMap(),
                canStart = false
            )
        }
    }

    private fun updateDefaultSavePath(settings: UserSettings) {
        val current = _uiState.value
        if (current.source !is AddSource.Empty || current.preview !is PreviewState.Idle) return
        val saveDir = resolveSaveDir(settings)
        if (current.savePath == saveDir.absolutePath) return
        _uiState.update {
            it.copy(
                savePath = saveDir.absolutePath,
                canStart = AddTorrentValidation.canStart(
                    it.preview,
                    it.selectedFiles,
                    saveDir.absolutePath
                )
            )
        }
    }

    private fun currentSaveDir(): File {
        val path = _uiState.value.savePath
        if (path.isNotBlank()) {
            val dir = File(path)
            if (dir.isAbsolute) {
                dir.mkdirs()
                return dir
            }
        }
        return resolveSaveDir(UserSettings())
    }

    private suspend fun loadCurrentSaveDir(): File {
        val settings = try {
            settingsRepository.settings.first()
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            Log.w(TAG, "Не удалось прочитать настройки для папки сохранения", t)
            UserSettings()
        }
        return resolveSaveDir(settings)
    }

    private fun resolveSaveDir(settings: UserSettings): File {
        val selection = DownloadPathRules.select(
            configuredPath = settings.defaultSavePath,
            sdkInt = Build.VERSION.SDK_INT,
            packageName = app.packageName,
            externalFallback = app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
            filesDir = app.filesDir,
            usable = { dir ->
                (dir.isDirectory || dir.mkdirs()) && dir.canWrite()
            }
        )
        if (selection.unsafeExplicitPath) {
            Log.w(
                TAG,
                "Явная папка сохранения ${selection.directory} находится в Android/data; " +
                    "на Android 17+ это может вызвать FUSE-сбой"
            )
        }
        return selection.directory
    }

    private suspend fun readTorrentBytes(uri: Uri): TorrentFileData =
        withContext(Dispatchers.IO) {
            val resolver = app.contentResolver
            val name = runCatching {
                resolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (index >= 0) cursor.getString(index) else null
                    } else {
                        null
                    }
                }
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: "torrent.torrent"

            val bytes = resolver.openInputStream(uri)?.use { readLimited(it) }
                ?: throw IOException("Нет доступа к файлу")
            if (bytes.isEmpty()) throw TorrentEmptyException()
            TorrentFileData(bytes, name)
        }

    private suspend fun fetchTorrent(url: String): ByteArray =
        withContext(Dispatchers.IO) {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = NETWORK_TIMEOUT_MS
                readTimeout = NETWORK_TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "PocketTorrent")
            }
            try {
                val code = connection.responseCode
                if (code !in 200..299) throw IOException("HTTP $code")
                if (connection.contentLengthLong > AddTorrentValidation.MAX_TORRENT_BYTES) {
                    throw TorrentTooLargeException()
                }
                val bytes = connection.inputStream.use { readLimited(it) }
                if (bytes.isEmpty()) throw TorrentEmptyException()
                bytes
            } finally {
                connection.disconnect()
            }
        }

    private fun readLimited(input: InputStream): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > AddTorrentValidation.MAX_TORRENT_BYTES) {
                throw TorrentTooLargeException()
            }
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private fun fileNameFromUrl(url: String): String {
        val name = runCatching {
            URL(url).path.substringAfterLast('/').takeIf { it.isNotBlank() }
        }.getOrNull()
        return name ?: "torrent-${System.currentTimeMillis()}.torrent"
    }

    private fun inputErrorMessage(error: AddInputError): String = app.getString(
        when (error) {
            AddInputError.EMPTY -> R.string.add_error_empty
            AddInputError.UNSUPPORTED -> R.string.add_error_unsupported
            AddInputError.INVALID_MAGNET -> R.string.add_error_magnet
            AddInputError.INVALID_URL -> R.string.add_error_url
        }
    )

    private fun cancelSourceJob() {
        sourceJob?.cancel()
        sourceJob = null
    }

    private data class TorrentFileData(val bytes: ByteArray, val name: String)

    private class TorrentTooLargeException : Exception()

    private class TorrentEmptyException : Exception()

    private companion object {
        const val TAG = "AddTorrentViewModel"
        const val START_TIMEOUT_MS = 5_000L
        const val NETWORK_TIMEOUT_MS = 15_000

        val ACTIVE_STATUSES = setOf(
            TorrentUiStatus.DOWNLOADING,
            TorrentUiStatus.CHECKING,
            TorrentUiStatus.SEEDING
        )
    }
}
