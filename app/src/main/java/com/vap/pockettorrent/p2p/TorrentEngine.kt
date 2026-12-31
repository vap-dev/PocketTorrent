package com.vap.pockettorrent.p2p

import android.content.Context
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.content.FileProvider
import com.vap.pockettorrent.data.prefs.UserSettings
import com.vap.pockettorrent.p2p.model.FilePriorityUi
import com.vap.pockettorrent.p2p.model.FileStateUi
import com.vap.pockettorrent.p2p.model.PauseReason
import com.vap.pockettorrent.p2p.model.PeerUi
import com.vap.pockettorrent.p2p.model.PreviewFile
import com.vap.pockettorrent.p2p.model.PreviewState
import com.vap.pockettorrent.p2p.model.SessionStatsUi
import com.vap.pockettorrent.p2p.model.TorrentDetailUi
import com.vap.pockettorrent.p2p.model.TorrentStateUi
import com.vap.pockettorrent.p2p.model.TorrentUiStatus
import com.vap.pockettorrent.p2p.model.TrackerStatusUi
import com.vap.pockettorrent.p2p.model.TrackerUi
import com.vap.pockettorrent.storage.DownloadPathRules
import com.vap.pockettorrent.storage.TorrentStorageMigrator
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.libtorrent4j.AddTorrentParams
import org.libtorrent4j.AnnounceEntry
import org.libtorrent4j.FileStorage
import org.libtorrent4j.Priority
import org.libtorrent4j.SessionManager
import org.libtorrent4j.SessionParams
import org.libtorrent4j.SettingsPack
import org.libtorrent4j.Sha1Hash
import org.libtorrent4j.TorrentFlags
import org.libtorrent4j.TorrentHandle
import org.libtorrent4j.TorrentInfo
import org.libtorrent4j.TorrentStatus
import org.libtorrent4j.Vectors
import org.libtorrent4j.swig.error_code
import org.libtorrent4j.swig.libtorrent
import org.libtorrent4j.swig.settings_pack
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Реальный движок на libtorrent4j (итерация 2.3).
 *
 * Все вызовы libtorrent выполняются только на [Dispatchers.IO] и
 * сериализуются [ioMutex]. Alert-поток libtorrent не выполняет работу сам:
 * [AlertDispatcher] кладёт событие в [alertChannel], а отдельная корутина
 * обрабатывает события по порядку под тем же [ioMutex].
 */
class TorrentEngine(
    context: Context,
    private val metadataFallback: suspend (String) -> TorrentDisplayMetadata? = { null },
    private val savePathFallback: suspend (String) -> String? = { null },
    private val onSavePathMigrated: suspend (String, String) -> Unit = { _, _ -> }
) : TorrentEngineApi {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val ioMutex = Mutex()
    private val storage = FastResumeStorage(appContext)

    private val _torrents = MutableStateFlow<List<TorrentStateUi>>(emptyList())
    override val torrents: StateFlow<List<TorrentStateUi>> = _torrents.asStateFlow()

    private val _totalStats = MutableStateFlow(SessionStatsUi())
    override val totalStats: StateFlow<SessionStatsUi> = _totalStats.asStateFlow()

    private val _preview = MutableStateFlow<PreviewState>(PreviewState.Idle)
    override val preview: StateFlow<PreviewState> = _preview.asStateFlow()

    private val started = AtomicBoolean(false)

    @Volatile
    private var session: SessionManager? = null

    @Volatile
    private var dispatcher: AlertDispatcher? = null

    @Volatile
    private var alertChannel: Channel<EngineEvent>? = null

    @Volatile
    private var filePathCache: Map<String, List<String>> = emptyMap()

    private val metadataCache = mutableMapOf<String, TorrentDisplayMetadata>()
    private val metadataFallbackTried = mutableSetOf<String>()

    private var startJob: Job? = null
    private var consumerJob: Job? = null
    private var statsJob: Job? = null

    /** Причины паузы, выставленные пользователем/политиками. */
    private val pauseReasons = mutableMapOf<String, PauseReason>()

    /**
     * Hash, для которых пользователь вручную возобновил раздачу после
     * SEEDING_STOP. Подавляет повторный автостоп до force-recheck/перезапуска.
     */
    private val autoStopSuppressed = mutableSetOf<String>()

    /** Torrents, для которых ожидается/показан предпросмотр. */
    private val previewSaveDirs = mutableMapOf<String, File>()
    private var currentPreviewHash: String? = null
    private var previewTimeoutJob: Job? = null

    /** Отложенные подтверждения предпросмотра (ADD_TORRENT ещё не пришёл). */
    private val pendingConfirms = mutableMapOf<String, Map<Int, FilePriorityUi>>()

    /** Отменённые до прихода ADD_TORRENT добавления. */
    private val canceledAdds = mutableSetOf<String>()

    /** Ожидающие завершения SAVE_RESUME_DATA (для stopGracefully). */
    private val pendingSaves = mutableMapOf<String, CompletableDeferred<Unit>>()

    private val debounceJobs = mutableMapOf<String, Job>()
    private val errorHashes = mutableSetOf<String>()
    private val migratedHashes = mutableSetOf<String>()

    @Volatile
    private var settings = UserSettings()

    override fun start() {
        if (!started.compareAndSet(false, true)) return

        startJob = scope.launch {
            try {
                ioMutex.withLock {
                    createSessionLocked()
                }
                startAlertConsumer()
                startStatsLoop()
            } catch (t: Throwable) {
                Log.e(TAG, "Не удалось запустить сессию libtorrent", t)
                started.set(false)
                _preview.value = PreviewState.Error(
                    message = "Движок не запущен: ${t.message ?: "неизвестная ошибка"}",
                    retryable = true
                )
            }
        }
    }

    override suspend fun stopGracefully() {
        startJob?.join()
        statsJob?.cancel()
        statsJob = null

        val waiters = mutableListOf<CompletableDeferred<Unit>>()
        ioMutex.withLock {
            debounceJobs.values.forEach { it.cancel() }
            debounceJobs.clear()
            previewTimeoutJob?.cancel()
            previewTimeoutJob = null

            val sm = session
            if (sm != null) {
                sm.swig().get_torrents().forEach { swigHandle ->
                    val handle = TorrentHandle(swigHandle)
                    if (!handle.isValid()) return@forEach

                    val hash = handle.infoHash().toHex()
                    val status = runCatching { handle.status() }.getOrNull()
                    if (status != null &&
                        PauseReasonRules.shouldPauseOnExit(
                            paused = isPaused(status),
                            finished = status.isFinished(),
                            seeding = status.isSeeding(),
                            existing = pauseReasons[hash]
                        )
                    ) {
                        pauseReasons[hash] = PauseReason.USER
                        clearAutoManaged(handle, PauseReason.USER)
                        runCatching { handle.pause() }
                    }
                    val done = CompletableDeferred<Unit>()
                    pendingSaves[hash] = done
                    waiters += done
                    try {
                        if (handle.status().hasMetadata()) {
                            handle.saveResumeData(TorrentHandle.SAVE_INFO_DICT)
                        } else {
                            handle.saveResumeData()
                        }
                    } catch (t: Throwable) {
                        Log.w(TAG, "saveResumeData при остановке не удался: $hash", t)
                        done.complete(Unit)
                    }
                }
            }
        }

        withTimeoutOrNull(STOP_TIMEOUT_MS) {
            waiters.forEach { it.await() }
        }

        ioMutex.withLock {
            val sm = session
            if (sm != null) {
                // Перед остановкой сессии фиксируем финальное состояние:
                // после «Выхода» задачи должны остаться на паузе, а не
                // выглядеть активными до следующего запуска движка.
                updateLocked(sm)
                dispatcher?.let { sm.removeListener(it) }
                sm.stop()
            }
            pendingSaves.clear()
            consumerJob?.cancel()
            consumerJob = null
            alertChannel?.close()
            alertChannel = null
            dispatcher = null
            session = null
            started.set(false)
        }
    }

    override fun addMagnet(magnetUri: String, saveDir: File, paused: Boolean) {
        launchOp { sm ->
            previewTimeoutJob?.cancel()
            previewTimeoutJob = null
            val params = runCatching { AddTorrentParams.parseMagnetUri(magnetUri) }
                .getOrElse { t ->
                    Log.w(TAG, "Некорректная magnet-ссылка", t)
                    _preview.value = PreviewState.Error(
                        message = "Некорректная magnet-ссылка",
                        retryable = false
                    )
                    return@launchOp
                }

            val hash = hashOf(params)
            params.savePath = saveDir.absolutePath
            if (MagnetPreviewRules.useUploadMode(paused)) {
                // PAUSED не даёт libtorrent подключаться к трекеру/пирам,
                // поэтому метаданные не придут. UPLOAD_MODE качает только их.
                params.flags = params.flags
                    .and_(TorrentFlags.PAUSED.inv())
                    .or_(TorrentFlags.UPLOAD_MODE)
                if (MagnetPreviewRules.previewDetachesAutoManaged()) {
                    params.flags = params.flags.and_(TorrentFlags.AUTO_MANAGED.inv())
                }
            }
            if (!settings.pex) params.flags = params.flags.or_(TorrentFlags.DISABLE_PEX)

            if (hash != null) {
                previewSaveDirs[hash] = saveDir
                if (paused) pauseReasons[hash] = PauseReason.USER
                currentPreviewHash = hash
                _preview.value = PreviewState.LoadingMetadata
                updateLocked(sm)
                previewTimeoutJob = scope.launch {
                    delay(METADATA_TIMEOUT_MS)
                    ioMutex.withLock {
                        if (currentPreviewHash != hash ||
                            _preview.value !is PreviewState.LoadingMetadata
                        ) {
                            return@withLock
                        }

                        previewTimeoutJob = null
                        val currentSession = session ?: return@withLock
                        val handle = findHandleLocked(currentSession, hash)
                        if (handle != null) {
                            pauseReasons.remove(hash)
                            runCatching { currentSession.remove(handle) }
                        } else {
                            canceledAdds += hash
                        }

                        clearPreview(hash)
                        filePathCache = filePathCache - hash
                        clearMetadataCache(hash)
                        runCatching { storage.delete(hash) }
                        _preview.value = PreviewState.Error(
                            message = "Не удалось получить метаданные. Попробуйте ещё раз.",
                            retryable = true
                        )
                        updateLocked(currentSession)
                    }
                }
            } else {
                _preview.value = PreviewState.Error(
                    message = "В magnet-ссылке нет info-hash",
                    retryable = false
                )
                return@launchOp
            }

            sm.swig().async_add_torrent(params.swig())
        }
    }

    override fun addTorrentFile(torrentBytes: ByteArray, saveDir: File, paused: Boolean) {
        launchOp { sm ->
            previewTimeoutJob?.cancel()
            previewTimeoutJob = null
            val info = runCatching { TorrentInfo(torrentBytes) }.getOrElse { t ->
                Log.w(TAG, "Не удалось разобрать .torrent", t)
                _preview.value = PreviewState.Error(
                    message = "Не удалось разобрать .torrent",
                    retryable = false
                )
                return@launchOp
            }

            val hash = info.infoHash().toHex()
            val params = AddTorrentParams()
            params.torrentInfo = info
            val sourceHints = TorrentSourceHintsReader.read(torrentBytes)
            if (sourceHints.trackers.isNotEmpty()) {
                params.trackers = sourceHints.trackers
            }
            if (sourceHints.webSeeds.isNotEmpty()) {
                params.urlSeeds = sourceHints.webSeeds
            }
            params.savePath = saveDir.absolutePath
            if (paused) params.flags = params.flags.or_(TorrentFlags.PAUSED)
            if (!settings.pex) params.flags = params.flags.or_(TorrentFlags.DISABLE_PEX)

            previewSaveDirs[hash] = saveDir
            if (paused) pauseReasons[hash] = PauseReason.USER
            currentPreviewHash = hash
            _preview.value = buildPreview(info, hash, saveDir, seeds = 0, peers = 0)
            updateLocked(sm)

            runCatching { storage.writeTorrent(hash, torrentBytes) }
            sm.swig().async_add_torrent(params.swig())
        }
    }

    override fun confirmPreview(
        infoHash: String,
        selectedFiles: Map<Int, FilePriorityUi>,
        saveDir: File
    ) {
        launchOp { sm ->
            val handle = findHandleLocked(sm, infoHash)
            if (handle == null) {
                // ADD_TORRENT ещё не обработан — применим при его получении.
                pendingConfirms[infoHash] = selectedFiles
                return@launchOp
            }

            applyPreviewConfirmLocked(handle, infoHash, selectedFiles)
            updateLocked(sm)
        }
    }

    override fun cancelPreview(infoHash: String) {
        launchOp { sm ->
            val handle = findHandleLocked(sm, infoHash)
            if (handle != null) {
                pauseReasons.remove(infoHash)
                runCatching { sm.remove(handle) }
            } else {
                canceledAdds += infoHash
            }
            clearPreview(infoHash)
            filePathCache = filePathCache - infoHash
            clearMetadataCache(infoHash)
            runCatching { storage.delete(infoHash) }
            updateLocked(sm)
        }
    }

    override fun pauseTorrent(hash: String, reason: PauseReason) {
        launchOp { sm ->
            val handle = findHandleLocked(sm, hash) ?: return@launchOp
            pauseReasons[hash] = reason
            clearAutoManaged(handle, reason)
            handle.pause()
            debounceJobs.remove(hash)?.cancel()
            requestSaveResume(handle)
            updateLocked(sm)
        }
    }

    override fun resumeTorrent(hash: String, expectedReason: PauseReason) {
        launchOp { sm ->
            val current = pauseReasons[hash]
            if (!PauseReasonRules.canResume(current, expectedReason)) return@launchOp

            val handle = findHandleLocked(sm, hash) ?: return@launchOp
            if (current == PauseReason.SEEDING_STOP) {
                autoStopSuppressed += hash
            }
            pauseReasons.remove(hash)
            errorHashes.remove(hash)
            handle.resume()
            restoreAutoManaged(handle)
            updateLocked(sm)
        }
    }

    override fun pauseActiveByPolicy(reason: PauseReason) {
        launchOp { sm ->
            handlesLocked(sm).forEach { handle ->
                if (!handle.isValid()) return@forEach
                val st = runCatching { handle.status() }.getOrNull() ?: return@forEach
                val hash = handle.infoHash().toHex()

                if (isPaused(st)) return@forEach
                if (!PauseReasonRules.canPauseByPolicy(
                        active = true,
                        finished = st.isFinished(),
                        seeding = st.isSeeding(),
                        existing = pauseReasons[hash],
                        requested = reason
                    )
                ) {
                    return@forEach
                }

                pauseReasons[hash] = reason
                clearAutoManaged(handle, reason)
                handle.pause()
                requestSaveResume(handle)
            }
            updateLocked(sm)
        }
    }

    override fun resumePolicyPaused(reason: PauseReason) {
        launchOp { sm ->
            handlesLocked(sm).forEach { handle ->
                if (!handle.isValid()) return@forEach
                val hash = handle.infoHash().toHex()
                if (pauseReasons[hash] != reason) return@forEach

                pauseReasons.remove(hash)
                handle.resume()
                restoreAutoManaged(handle)
            }
            updateLocked(sm)
        }
    }

    override fun removeTorrent(hash: String, deleteFiles: Boolean) {
        launchOp { sm ->
            val handle = findHandleLocked(sm, hash)
            if (handle != null) {
                if (deleteFiles) deleteTorrentFilesLocked(handle)
                runCatching { sm.remove(handle) }
            }

            pauseReasons.remove(hash)
            autoStopSuppressed.remove(hash)
            errorHashes.remove(hash)
            pendingSaves.remove(hash)?.complete(Unit)
            debounceJobs.remove(hash)?.cancel()
            clearPreview(hash)
            filePathCache = filePathCache - hash
            clearMetadataCache(hash)
            runCatching { storage.delete(hash) }
            updateLocked(sm)
        }
    }

    override fun forceRecheck(hash: String) {
        launchOp { sm ->
            val handle = findHandleLocked(sm, hash) ?: return@launchOp
            errorHashes.remove(hash)
            autoStopSuppressed.remove(hash)
            handle.forceRecheck()
            updateLocked(sm)
        }
    }

    override fun setFilePriority(hash: String, fileIndex: Int, priority: FilePriorityUi) {
        launchOp { sm ->
            val handle = findHandleLocked(sm, hash) ?: return@launchOp
            runCatching { handle.filePriority(fileIndex, priority.toPriority()) }
        }
    }

    override fun addTracker(hash: String, url: String) {
        launchOp { sm ->
            val handle = findHandleLocked(sm, hash) ?: return@launchOp
            runCatching { handle.addTracker(AnnounceEntry(url)) }
        }
    }

    override fun observeDetail(hash: String): Flow<TorrentDetailUi> = flow {
        while (currentCoroutineContext().isActive) {
            val detail = detailFor(hash) ?: break
            emit(detail)
            delay(1000)
        }
    }

    override fun openFile(hash: String, fileIndex: Int): Uri {
        val savePath = _torrents.value.firstOrNull { it.infoHash == hash }?.savePath ?: return Uri.EMPTY
        val relativePath = filePathCache[hash]?.getOrNull(fileIndex) ?: return Uri.EMPTY
        val file = File(savePath, relativePath)
        if (!file.isFile) return Uri.EMPTY

        return runCatching {
            FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
        }.getOrElse {
            Uri.EMPTY
        }
    }

    override fun applyUserSettings(settings: UserSettings) {
        val normalized = settings.normalized()
        this.settings = normalized
        Log.i(
            TAG,
            "Настройки движка: autoStopSeeding=${normalized.autoStopSeeding}, " +
                "dht=${normalized.dht}, pex=${normalized.pex}, " +
                "dlLimit=${normalized.downloadLimitBytes}, ulLimit=${normalized.uploadLimitBytes}, " +
                "maxDl=${normalized.maxActiveDownloads}, maxSeed=${normalized.maxActiveSeeds}"
        )

        launchOp { sm ->
            sm.applySettings(buildSettingsPack(normalized))

            handlesLocked(sm).forEach { handle ->
                if (!handle.isValid()) return@forEach
                if (normalized.pex) {
                    handle.unsetFlags(TorrentFlags.DISABLE_PEX)
                } else {
                    handle.setFlags(TorrentFlags.DISABLE_PEX)
                }
            }
        }
    }

    // ---------------------------------------------------------------------
    // Запуск/остановка
    // ---------------------------------------------------------------------

    private suspend fun createSessionLocked() {
        val incoming = Channel<EngineEvent>(Channel.UNLIMITED)
        alertChannel = incoming

        val sessionManager = SessionManager()
        val listener = AlertDispatcher { event -> incoming.trySend(event) }
        dispatcher = listener
        sessionManager.addListener(listener)
        sessionManager.start(SessionParams(buildSettingsPack(settings)))
        session = sessionManager

        restoreSavedTorrentsLocked(sessionManager)
        updateLocked(sessionManager)
    }

    private fun startAlertConsumer() {
        val channel = alertChannel ?: return
        consumerJob?.cancel()
        consumerJob = scope.launch {
            for (event in channel) {
                try {
                    ioMutex.withLock {
                        handleEventLocked(event)
                    }
                } catch (t: Throwable) {
                    Log.e(TAG, "Ошибка обработки alert $event", t)
                }
            }
        }
    }

    private fun startStatsLoop() {
        statsJob?.cancel()
        statsJob = scope.launch {
            while (isActive) {
                try {
                    ioMutex.withLock {
                        session?.let { updateLocked(it) }
                    }
                } catch (t: Throwable) {
                    Log.w(TAG, "Ошибка обновления статистики", t)
                }
                delay(1000)
            }
        }
    }

    private suspend fun restoreSavedTorrentsLocked(sm: SessionManager) {
        val hashes = runCatching { storage.listHashes() }.getOrElse { emptyList() }
        for (hash in hashes) {
            val resume = runCatching { storage.readResume(hash) }.getOrNull()
            var skipRestore = false
            if (resume != null) {
                val restored = runCatching {
                    val ec = error_code()
                    val swigParams = libtorrent.read_resume_data_ex(
                        Vectors.bytes2byte_vector(resume),
                        ec
                    )
                    if (ec.failed()) {
                        Log.w(TAG, "resume-data повреждены для $hash: ${ec.message()}")
                        false
                    } else {
                        val params = AddTorrentParams(swigParams)
                        if (!settings.pex) {
                            params.flags = params.flags.or_(TorrentFlags.DISABLE_PEX)
                        }
                        val oldSavePath = params.savePath.ifBlank {
                            savePathFallback(hash).orEmpty()
                        }
                        if (DownloadPathRules.shouldMigrateExternalSavePath(
                                path = oldSavePath,
                                sdkInt = Build.VERSION.SDK_INT,
                                packageName = appContext.packageName
                            )
                        ) {
                            val newRoot = migrateTorrentFilesLocked(hash, params, oldSavePath)
                            if (newRoot == null) {
                                skipRestore = true
                                false
                            } else {
                                params.savePath = newRoot.absolutePath
                                migratedHashes += hash
                                sm.swig().async_add_torrent(params.swig())
                                true
                            }
                        } else {
                            sm.swig().async_add_torrent(params.swig())
                            true
                        }
                    }
                }.getOrElse { t ->
                    Log.w(TAG, "Не удалось восстановить $hash из resume", t)
                    false
                }
                if (skipRestore) {
                    Log.w(
                        TAG,
                        "Торрент $hash не восстановлен: миграция с внешнего пути не удалась, " +
                            "старый savePath сохранён"
                    )
                    continue
                }
                if (restored) continue
            }

            val torrentBytes = runCatching { storage.readTorrent(hash) }.getOrNull() ?: continue
            val fallbackPath = settings.defaultSavePath.takeIf { it.isNotBlank() } ?: continue
            runCatching {
                val info = TorrentInfo(torrentBytes)
                val params = AddTorrentParams()
                params.torrentInfo = info
                params.savePath = fallbackPath
                if (!settings.pex) {
                    params.flags = params.flags.or_(TorrentFlags.DISABLE_PEX)
                }
                sm.swig().async_add_torrent(params.swig())
            }.onFailure { t ->
                Log.w(TAG, "Не удалось восстановить $hash из .torrent", t)
            }
        }
    }

    /**
     * Копирует файлы торрента в filesDir/Download и возвращает новый корень.
     * null означает, что миграция не прошла и торрент нельзя открывать по
     * старому внешнему пути на затронутой ОС.
     */
    private suspend fun migrateTorrentFilesLocked(
        hash: String,
        params: AddTorrentParams,
        oldSavePath: String
    ): File? {
        val torrentInfo = runCatching { params.torrentInfo }.getOrNull()
            ?: runCatching {
                storage.readTorrent(hash)?.let { TorrentInfo(it) }
            }.getOrNull()
        if (torrentInfo == null) {
            Log.w(TAG, "Миграция $hash: не удалось получить список файлов торрента")
            return null
        }

        val relativePaths = runCatching {
            val fs = torrentInfo.files()
            (0 until fs.numFiles()).map { index ->
                if (fs.fileAbsolutePath(index)) {
                    throw IllegalStateException("абсолютный путь файла в торренте")
                }
                fs.filePath(index)
            }
        }.getOrNull()
        if (relativePaths.isNullOrEmpty()) {
            Log.w(TAG, "Миграция $hash: пустой список файлов")
            return null
        }

        val newRoot = DownloadPathRules.internalDownloadDir(appContext.filesDir)
        val outcome = TorrentStorageMigrator.migrate(
            oldRoot = File(oldSavePath),
            newRoot = newRoot,
            relativePaths = relativePaths
        )
        if (!outcome.success) {
            Log.w(TAG, "Миграция $hash не удалась: ${outcome.error}")
            return null
        }

        Log.i(
            TAG,
            "Миграция $hash завершена: скопировано=${outcome.filesCopied}, " +
                "уже было=${outcome.filesReused}, нет исходных=${outcome.filesMissing}, " +
                "байт=${outcome.bytesCopied}, savePath=${newRoot.absolutePath}"
        )
        return newRoot
    }

    // ---------------------------------------------------------------------
    // Обработка алертов
    // ---------------------------------------------------------------------

    private suspend fun handleEventLocked(event: EngineEvent) {
        when (event) {
            is EngineEvent.AddTorrent -> {
                val hash = event.infoHash
                if (event.isError) {
                    if (hash != null && previewSaveDirs.containsKey(hash)) {
                        clearPreview(hash)
                        _preview.value = PreviewState.Error(
                            message = "Не удалось добавить торрент: ${event.errorMessage}",
                            retryable = true
                        )
                    }
                    return
                }

                if (hash != null) {
                    val handle = session?.let { findHandleLocked(it, hash) }
                    if (hash in canceledAdds) {
                        canceledAdds.remove(hash)
                        if (handle != null) {
                            session?.let { sm -> runCatching { sm.remove(handle) } }
                        }
                        clearPreview(hash)
                        filePathCache = filePathCache - hash
                        clearMetadataCache(hash)
                        runCatching { storage.delete(hash) }
                        return
                    }
                if (handle != null) {
                    if (hash in migratedHashes) {
                        val newPath = runCatching { handle.savePath() }.getOrNull().orEmpty()
                        if (newPath.isNotBlank()) {
                            runCatching { onSavePathMigrated(hash, newPath) }
                                .onSuccess { migratedHashes.remove(hash) }
                                .onFailure {
                                    Log.w(TAG, "Не удалось обновить savePath $hash в Room", it)
                                }
                            requestSaveResume(handle)
                        }
                    }
                    pendingConfirms.remove(hash)?.let { selected ->
                        applyPreviewConfirmLocked(handle, hash, selected)
                    }
                        val st = runCatching { handle.status() }.getOrNull()
                        if (st != null) {
                            applySeedingStopLocked(handle, st, hash)
                            if (st.hasMetadata()) {
                                cacheFilePathsLocked(handle, st)
                                requestSaveResume(handle)
                            }
                            // Приостановленный торрент (preview-добавление или
                            // restore из resume с paused-флагом) не должен
                            // стартовать сам: снимаем с авто-очереди.
                            if (isPaused(st)) {
                                clearAutoManaged(handle, pauseReasons[hash] ?: PauseReason.USER)
                            }
                        }
                    }
                }
                session?.let { updateLocked(it) }
            }

            is EngineEvent.MetadataReceived -> {
                val hash = event.infoHash
                if (hash == currentPreviewHash) {
                    previewTimeoutJob?.cancel()
                    previewTimeoutJob = null
                }
                if (event.files.isNotEmpty()) {
                    filePathCache = filePathCache + (hash to event.files.map { it.path })
                }
                val saveDir = previewSaveDirs[hash]
                if (hash == currentPreviewHash && saveDir != null) {
                    if (event.files.isNotEmpty()) {
                        _preview.value = buildPreviewFromSnapshot(
                            hash = hash,
                            name = event.name,
                            totalSize = event.totalSize,
                            files = event.files,
                            saveDir = saveDir,
                            seeds = event.seeds,
                            peers = event.peers
                        )
                    } else {
                        val handle = session?.let { findHandleLocked(it, hash) }
                        val ti = handle?.let { safeTorrentInfo(it) }
                        if (ti != null) {
                            _preview.value = buildPreview(
                                ti = ti,
                                hash = hash,
                                saveDir = saveDir,
                                seeds = event.seeds,
                                peers = event.peers
                            )
                        }
                    }
                }

                session?.let { sm ->
                    findHandleLocked(sm, hash)?.let { requestSaveResume(it) }
                }
                if (MagnetPreviewRules.shouldPauseAfterMetadata(currentPreviewHash, hash)) {
                    val handle = session?.let { findHandleLocked(it, hash) }
                    if (handle != null) {
                        pauseReasons[hash] = PauseReason.USER
                        clearAutoManaged(handle, PauseReason.USER)
                        runCatching { handle.pause() }
                        requestSaveResume(handle)
                    }
                }
                session?.let { updateLocked(it) }
            }

            is EngineEvent.TorrentFinished -> {
                val hash = event.infoHash
                val sm = session ?: return
                val handle = findHandleLocked(sm, hash) ?: return
                if (!handle.isValid()) return

                requestSaveResume(handle)
                updateLocked(sm)
            }

            is EngineEvent.StateChanged -> {
                session?.let { sm ->
                    findHandleLocked(sm, event.infoHash)?.let { scheduleResumeSave(it) }
                }
                session?.let { updateLocked(it) }
            }

            is EngineEvent.SaveResumeData -> {
                saveResumeDataLocked(event)
            }

            is EngineEvent.SaveResumeDataFailed -> {
                val hash = event.infoHash
                Log.w(
                    TAG,
                    "saveResumeData failed${hash?.let { " для $it" } ?: ""}: ${event.errorMessage}"
                )
                if (hash != null) pendingSaves.remove(hash)?.complete(Unit)
            }

            is EngineEvent.TorrentError -> {
                val hash = event.infoHash
                val sm = session ?: return
                val handle = findHandleLocked(sm, hash) ?: return
                if (!handle.isValid()) return
                errorHashes += hash
                Log.e(
                    TAG,
                    "Ошибка торрента $hash: ${event.errorMessage} (${event.filename})"
                )
                requestSaveResume(handle)
                updateLocked(sm)
            }
        }
    }

    private suspend fun saveResumeDataLocked(event: EngineEvent.SaveResumeData) {
        val hash = event.infoHash
        val resumeBytes = event.resumeBytes
        if (resumeBytes != null && resumeBytes.isNotEmpty()) {
            runCatching { storage.writeResume(hash, resumeBytes) }
                .onFailure { Log.w(TAG, "Не удалось записать resume для $hash", it) }
        } else {
            Log.w(TAG, "Пустые resume-data для $hash — файл не обновлён")
        }

        val torrentBytes = event.torrentBytes
        if (torrentBytes != null && torrentBytes.isNotEmpty()) {
            runCatching { storage.writeTorrent(hash, torrentBytes) }
                .onFailure { Log.w(TAG, "Не удалось записать .torrent для $hash", it) }
        }

        pendingSaves.remove(hash)?.complete(Unit)
    }

    // ---------------------------------------------------------------------
    // Вспомогательные операции под ioMutex
    // ---------------------------------------------------------------------

    private fun applyPreviewConfirmLocked(
        handle: TorrentHandle,
        hash: String,
        selectedFiles: Map<Int, FilePriorityUi>
    ) {
        val ti = safeTorrentInfo(handle)
        val fileCount = ti?.files()?.numFiles() ?: selectedFiles.keys.maxOrNull()?.plus(1) ?: 0
        if (fileCount > 0) {
            val priorities = Priority.array(Priority.DEFAULT, fileCount)
            selectedFiles.forEach { (index, priority) ->
                if (index in 0 until fileCount) {
                    priorities[index] = priority.toPriority()
                }
            }
            runCatching { handle.prioritizeFiles(priorities) }
        }

        pauseReasons.remove(hash)
        errorHashes.remove(hash)
        runCatching { handle.unsetFlags(TorrentFlags.UPLOAD_MODE) }
        runCatching { handle.resume() }
        restoreAutoManaged(handle)
        requestSaveResume(handle)
        clearPreview(hash)
    }

    private fun clearPreview(hash: String) {
        previewSaveDirs.remove(hash)
        pendingConfirms.remove(hash)
        if (currentPreviewHash == hash) {
            currentPreviewHash = null
            previewTimeoutJob?.cancel()
            previewTimeoutJob = null
            _preview.value = PreviewState.Idle
        }
    }

    private fun clearMetadataCache(hash: String) {
        metadataCache.remove(hash)
        metadataFallbackTried.remove(hash)
    }

    private fun requestSaveResume(handle: TorrentHandle) {
        if (!handle.isValid()) return
        try {
            if (handle.status().hasMetadata()) {
                handle.saveResumeData(TorrentHandle.SAVE_INFO_DICT)
            } else {
                handle.saveResumeData()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "saveResumeData не удался", t)
        }
    }

    /**
     * Единое правило автостопа: используется при появлении handle после
     * restore, в TorrentFinished и в stats-loop. На paused handle причину
     * SEEDING_STOP не выставляет — иначе она станет stale после применения
     * resume-флагов.
     */
    private fun applySeedingStopLocked(
        handle: TorrentHandle,
        st: TorrentStatus,
        hash: String
    ) {
        val action = SeedingStopRules.decide(
            paused = isPaused(st),
            finished = st.isFinished(),
            seeding = st.isSeeding(),
            autoStopSeeding = settings.autoStopSeeding,
            ratio = ratioOf(st),
            ratioLimit = settings.ratioLimit,
            currentReason = pauseReasons[hash],
            autoStopSuppressed = hash in autoStopSuppressed
        )

        when (action) {
            SeedingStopAction.PAUSE -> {
                pauseReasons[hash] = PauseReason.SEEDING_STOP
                clearAutoManaged(handle, PauseReason.SEEDING_STOP)
                runCatching { handle.pause() }
                requestSaveResume(handle)
            }

            SeedingStopAction.CLEAR_STALE_REASON -> {
                pauseReasons.remove(hash)
            }

            SeedingStopAction.NONE -> Unit
        }
    }

    /**
     * Снимает флаг AUTO_MANAGED: приостановленная приложением раздача не
     * должна возобновляться авто-менеджером libtorrent.
     */
    private fun clearAutoManaged(handle: TorrentHandle, reason: PauseReason) {
        if (!handle.isValid()) return
        if (AutoManagedRules.clearOnPause(reason)) {
            runCatching { handle.unsetFlags(TorrentFlags.AUTO_MANAGED) }
        }
    }

    /**
     * Возвращает флаг AUTO_MANAGED после возобновления/активации, чтобы
     * лимиты active_downloads/active_seeds снова применялись.
     */
    private fun restoreAutoManaged(handle: TorrentHandle) {
        if (!handle.isValid()) return
        if (AutoManagedRules.restoreOnResume()) {
            runCatching { handle.setFlags(TorrentFlags.AUTO_MANAGED) }
        }
    }

    /**
     * Debounce-сохранение resume по STATE_CHANGED (SPEC 8.3): не чаще одного
     * раза в 60 секунд на торрент.
     */
    private fun scheduleResumeSave(handle: TorrentHandle, delayMs: Long = RESUME_DEBOUNCE_MS) {
        if (!handle.isValid()) return
        val hash = handle.infoHash().toHex()
        debounceJobs.remove(hash)?.cancel()
        debounceJobs[hash] = scope.launch {
            delay(delayMs)
            ioMutex.withLock {
                if (session == null) return@withLock
                val current = session?.let { findHandleLocked(it, hash) } ?: return@withLock
                requestSaveResume(current)
            }
        }
    }

    private suspend fun updateLocked(sm: SessionManager) {
        val handles = handlesLocked(sm)
        val result = ArrayList<TorrentStateUi>(handles.size)

        for (handle in handles) {
            if (!handle.isValid()) continue
            val st = runCatching { handle.status() }.getOrNull() ?: continue
            val hash = handle.infoHash().toHex()

            applySeedingStopLocked(handle, st, hash)

            cacheFilePathsLocked(handle, st)
            result += toStateUi(handle, st, hash)
        }

        // Неподтверждённый предпросмотр не публикуем в списке и не отдаём
        // syncFromEngine, пока пользователь не нажал «Скачать».
        val visible = TorrentVisibility.visible(result, currentPreviewHash)
        _torrents.value = visible
        _totalStats.value = SessionStatsUi(
            downloadRate = visible.sumOf { it.downloadRate },
            uploadRate = visible.sumOf { it.uploadRate },
            activeCount = visible.count {
                it.status == TorrentUiStatus.DOWNLOADING ||
                    it.status == TorrentUiStatus.SEEDING ||
                    it.status == TorrentUiStatus.CHECKING
            },
            totalCount = visible.size
        )
    }

    private suspend fun toStateUi(
        handle: TorrentHandle,
        st: TorrentStatus,
        hash: String
    ): TorrentStateUi {
        val paused = isPaused(st)
        val reason = if (paused) pauseReasons[hash] else null
        val metadata = metadataForLocked(handle, st, hash)

        val addedRaw = runCatching { st.addedTime() }.getOrDefault(0L)
        val completedRaw = runCatching { st.completedTime() }.getOrDefault(0L)
        val addedAt = toEpochMillis(addedRaw) ?: System.currentTimeMillis()
        val completedAt = toEpochMillis(completedRaw)?.takeIf { st.isFinished() }

        return TorrentStateUi(
            infoHash = hash,
            name = metadata?.name.orEmpty(),
            status = resolveStatus(hash, st, reason),
            pauseReason = reason,
            progress = st.progress(),
            downloadedBytes = st.totalDone(),
            totalBytes = metadata?.totalBytes ?: if (st.isFinished()) st.totalDone() else 0L,
            downloadRate = st.downloadRate().toLong(),
            uploadRate = st.uploadRate().toLong(),
            etaSeconds = etaOf(st),
            peers = st.numPeers(),
            seeds = st.numSeeds(),
            ratio = ratioOf(st),
            savePath = runCatching { handle.savePath() }.getOrDefault(""),
            addedAt = addedAt,
            completedAt = completedAt
        )
    }

    private suspend fun metadataForLocked(
        handle: TorrentHandle,
        st: TorrentStatus,
        hash: String
    ): TorrentDisplayMetadata? {
        val cached = metadataCache[hash]
        if (cached != null && cached.name.isNotBlank() && cached.totalBytes > 0L) {
            return cached
        }

        val ti = safeTorrentInfo(handle)
        val info = ti?.let {
            TorrentDisplayMetadata(
                name = runCatching { it.name() }.getOrDefault(""),
                totalBytes = runCatching { it.totalSize() }.getOrDefault(0L)
            )
        }

        val needsFallback = info == null ||
            info.name.isBlank() ||
            info.totalBytes <= 0L
        val fallback = if (needsFallback && hash !in metadataFallbackTried) {
            metadataFallbackTried += hash
            runCatching { metadataFallback(hash) }.getOrNull()
        } else {
            null
        }

        val resolved = TorrentMetadataResolver.resolve(
            info = info,
            cached = cached,
            fallback = fallback,
            finished = st.isFinished(),
            totalDone = st.totalDone()
        )
        if (resolved != null) {
            metadataCache[hash] = resolved
        }
        return resolved
    }

    private fun resolveStatus(
        hash: String,
        st: TorrentStatus,
        reason: PauseReason?
    ): TorrentUiStatus {
        if (hash in errorHashes || st.errorCode().isError()) return TorrentUiStatus.ERROR

        if (isPaused(st)) {
            return reason?.toTorrentUiStatus() ?: TorrentUiStatus.PAUSED
        }

        return when (st.state()) {
            TorrentStatus.State.CHECKING_FILES,
            TorrentStatus.State.CHECKING_RESUME_DATA -> TorrentUiStatus.CHECKING

            else -> when {
                st.isSeeding() -> TorrentUiStatus.SEEDING
                st.isFinished() -> TorrentUiStatus.COMPLETED
                else -> TorrentUiStatus.DOWNLOADING
            }
        }
    }

    private suspend fun detailFor(hash: String): TorrentDetailUi? {
        return withContext(Dispatchers.IO) {
            ioMutex.withLock {
                val sm = session ?: return@withLock null
                val handle = findHandleLocked(sm, hash) ?: return@withLock null
                val st = runCatching { handle.status() }.getOrNull() ?: return@withLock null
                val state = toStateUi(handle, st, stHash(handle))

                val ti = safeTorrentInfo(handle)
                val fs: FileStorage? = ti?.files()
                val progress = runCatching { handle.fileProgress() }.getOrNull()
                val priorities = runCatching { handle.filePriorities() }.getOrNull()
                val baseDir = runCatching { handle.savePath() }.getOrDefault("")

                val files = if (fs != null) {
                    (0 until fs.numFiles()).map { index ->
                        val size = fs.fileSize(index)
                        val downloaded = progress?.getOrNull(index) ?: 0L
                        val priority = priorities?.getOrNull(index)?.toUiPriority()
                            ?: FilePriorityUi.NORMAL
                        FileStateUi(
                            index = index,
                            path = fs.filePath(index),
                            size = size,
                            downloadedBytes = downloaded,
                            progress = if (size > 0) downloaded.toFloat() / size else 0f,
                            priority = priority,
                            openable = priority != FilePriorityUi.SKIP &&
                                File(baseDir, fs.filePath(index)).isFile
                        )
                    }
                } else {
                    emptyList()
                }

                val trackers = runCatching { handle.trackers() }.getOrNull()
                    ?.map { entry ->
                        TrackerUi(
                            url = entry.url(),
                            status = if (entry.isVerified) {
                                TrackerStatusUi.WORKING
                            } else {
                                TrackerStatusUi.UNKNOWN
                            },
                            message = null,
                            peers = 0
                        )
                    }
                    ?: emptyList()

                val peers = runCatching { handle.peerInfo() }.getOrNull()
                    ?.map { peer ->
                        PeerUi(
                            endpoint = peer.ip(),
                            client = peer.client() ?: "",
                            downloadRate = peer.downSpeed().toLong(),
                            uploadRate = peer.upSpeed().toLong(),
                            progress = peer.progress(),
                            flags = peer.flags().toString(16)
                        )
                    }
                    ?: emptyList()

                TorrentDetailUi(
                    state = state,
                    infoHash = hash,
                    savePath = baseDir,
                    totalTimeMs = TorrentDurationRules.activeTimeMillis(st.activeDuration()),
                    ratio = ratioOf(st),
                    seedsConnected = st.numSeeds(),
                    seedsTotal = st.numComplete(),
                    peersConnected = st.numPeers(),
                    peersTotal = st.numIncomplete(),
                    files = files,
                    trackers = trackers,
                    peersList = peers
                )
            }
        }
    }

    private fun stHash(handle: TorrentHandle): String = handle.infoHash().toHex()

    private fun handlesLocked(sm: SessionManager): List<TorrentHandle> =
        runCatching {
            sm.swig().get_torrents().map { TorrentHandle(it) }
        }.getOrDefault(emptyList())

    private fun findHandleLocked(sm: SessionManager, hash: String): TorrentHandle? {
        val sha1 = runCatching { Sha1Hash.parseHex(hash) }.getOrNull() ?: return null
        val handle = runCatching { sm.find(sha1) }.getOrNull() ?: return null
        return handle.takeIf { it.isValid() }
    }

    private fun safeTorrentInfo(handle: TorrentHandle): TorrentInfo? {
        if (!handle.isValid()) return null
        return runCatching {
            if (handle.status().hasMetadata()) handle.torrentFile() else null
        }.getOrElse { t ->
            Log.w(TAG, "Не удалось получить TorrentInfo", t)
            null
        }
    }

    private fun cacheFilePathsLocked(handle: TorrentHandle, st: TorrentStatus) {
        val hash = handle.infoHash().toHex()
        if (filePathCache.containsKey(hash)) return
        if (!st.hasMetadata()) return
        val ti = safeTorrentInfo(handle) ?: return
        filePathCache = filePathCache + (hash to filePaths(ti))
    }

    private fun filePaths(ti: TorrentInfo): List<String> {
        val fs = ti.files()
        return (0 until fs.numFiles()).map { fs.filePath(it) }
    }

    private fun deleteTorrentFilesLocked(handle: TorrentHandle) {
        val ti = safeTorrentInfo(handle) ?: return
        val base = runCatching { File(handle.savePath()).canonicalFile }.getOrNull() ?: return
        val fs = ti.files()

        for (index in 0 until fs.numFiles()) {
            val target = runCatching {
                File(base, fs.filePath(index)).canonicalFile
            }.getOrNull() ?: continue

            val insideSaveDir = target == base ||
                target.path.startsWith(base.path + File.separator)
            if (insideSaveDir && target.isFile) {
                runCatching { target.delete() }
            }
        }
    }

    private fun buildPreview(
        ti: TorrentInfo,
        hash: String,
        saveDir: File,
        seeds: Int,
        peers: Int
    ): PreviewState.Ready {
        val fs = ti.files()
        val files = (0 until fs.numFiles()).map { index ->
            PreviewFile(
                index = index,
                path = fs.filePath(index),
                size = fs.fileSize(index)
            )
        }

        return PreviewState.Ready(
            infoHash = hash,
            name = ti.name(),
            totalSize = ti.totalSize(),
            files = files,
            seeds = seeds,
            peers = peers,
            freeSpaceBytes = runCatching { saveDir.usableSpace }.getOrDefault(0L),
            savePath = saveDir.absolutePath
        )
    }

    private fun buildPreviewFromSnapshot(
        hash: String,
        name: String,
        totalSize: Long,
        files: List<TorrentFileData>,
        saveDir: File,
        seeds: Int,
        peers: Int
    ): PreviewState.Ready = PreviewState.Ready(
        infoHash = hash,
        name = name,
        totalSize = totalSize,
        files = files.map { file ->
            PreviewFile(
                index = file.index,
                path = file.path,
                size = file.size
            )
        },
        seeds = seeds,
        peers = peers,
        freeSpaceBytes = runCatching { saveDir.usableSpace }.getOrDefault(0L),
        savePath = saveDir.absolutePath
    )

    private fun buildSettingsPack(s: UserSettings): SettingsPack {
        val pack = SettingsPack()
        pack.setInteger(
            settings_pack.int_types.active_downloads.swigValue(),
            s.maxActiveDownloads
        )
        pack.setInteger(
            settings_pack.int_types.active_seeds.swigValue(),
            s.maxActiveSeeds
        )
        pack.setInteger(
            settings_pack.int_types.download_rate_limit.swigValue(),
            s.downloadLimitBytes.clampToInt()
        )
        pack.setInteger(
            settings_pack.int_types.upload_rate_limit.swigValue(),
            s.uploadLimitBytes.clampToInt()
        )
        pack.setBoolean(settings_pack.bool_types.enable_dht.swigValue(), s.dht)
        pack.setBoolean(settings_pack.bool_types.enable_lsd.swigValue(), s.lpd)
        pack.setBoolean(settings_pack.bool_types.enable_outgoing_utp.swigValue(), s.utp)
        pack.setBoolean(settings_pack.bool_types.enable_incoming_utp.swigValue(), s.utp)

        val enc = if (s.encryption) {
            settings_pack.enc_policy.pe_enabled.swigValue()
        } else {
            settings_pack.enc_policy.pe_disabled.swigValue()
        }
        pack.setInteger(settings_pack.int_types.out_enc_policy.swigValue(), enc)
        pack.setInteger(settings_pack.int_types.in_enc_policy.swigValue(), enc)

        // settings_pack.int_types.cache_size в libtorrent4j 2.1.0-39 отсутствует
        // (диск-кэш удалён в libtorrent 2.x), см. LIBS_VERIFY.md §7.
        // PEX управляется per-torrent флагом TorrentFlags.DISABLE_PEX.
        return pack
    }

    private fun launchOp(block: suspend (SessionManager) -> Unit) {
        scope.launch {
            startJob?.join()
            ioMutex.withLock {
                val sm = session ?: return@withLock
                block(sm)
            }
        }
    }

    private fun hashOf(params: AddTorrentParams): String? = runCatching {
        val infoHashes = params.infoHashes
        (infoHashes.best ?: infoHashes.v1)?.toHex()
    }.getOrNull() ?: runCatching {
        params.torrentInfo?.infoHash()?.toHex()
    }.getOrNull()

    private fun isPaused(st: TorrentStatus): Boolean =
        st.flags().and_(TorrentFlags.PAUSED).non_zero()

    private fun ratioOf(st: TorrentStatus): Double {
        val downloaded = st.totalDownload()
        if (downloaded <= 0L) return 0.0
        return st.totalUpload().toDouble() / downloaded.toDouble()
    }

    private fun etaOf(st: TorrentStatus): Long {
        if (st.isFinished()) return 0
        val remaining = (st.totalWanted() - st.totalWantedDone()).coerceAtLeast(0L)
        val rate = st.downloadRate().toLong()
        return if (rate > 0) remaining / rate else -1
    }

    private fun toEpochMillis(value: Long): Long? {
        if (value <= 0L) return null
        // libtorrent отдаёт секунды; на случай уже миллисекундных значений.
        return if (value < 10_000_000_000L) value * 1000L else value
    }

    private fun Long.clampToInt(): Int = coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()

    private fun FilePriorityUi.toPriority(): Priority = when (this) {
        FilePriorityUi.SKIP -> Priority.IGNORE
        FilePriorityUi.NORMAL -> Priority.DEFAULT
        FilePriorityUi.HIGH -> Priority.TOP_PRIORITY
    }

    private fun Priority.toUiPriority(): FilePriorityUi = when (this) {
        Priority.IGNORE -> FilePriorityUi.SKIP
        Priority.TOP_PRIORITY -> FilePriorityUi.HIGH
        else -> FilePriorityUi.NORMAL
    }

    private fun PauseReason.toTorrentUiStatus(): TorrentUiStatus = when (this) {
        PauseReason.WIFI_POLICY -> TorrentUiStatus.WAITING_WIFI
        PauseReason.BATTERY_POLICY -> TorrentUiStatus.WAITING_BATTERY
        PauseReason.USER, PauseReason.SEEDING_STOP -> TorrentUiStatus.PAUSED
    }

    private companion object {
        const val TAG = "PocketTorrent"
        const val STOP_TIMEOUT_MS = 3000L
        const val RESUME_DEBOUNCE_MS = 60_000L
        const val METADATA_TIMEOUT_MS = 60_000L
    }
}
