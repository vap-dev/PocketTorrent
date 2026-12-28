package com.vap.pockettorrent.p2p

import android.net.Uri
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.random.Random

class FakeTorrentEngine : TorrentEngineApi {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _torrents = MutableStateFlow<List<TorrentStateUi>>(emptyList())
    override val torrents: StateFlow<List<TorrentStateUi>> = _torrents.asStateFlow()

    private val _totalStats = MutableStateFlow(SessionStatsUi())
    override val totalStats: StateFlow<SessionStatsUi> = _totalStats.asStateFlow()

    private val _preview = MutableStateFlow<PreviewState>(PreviewState.Idle)
    override val preview: StateFlow<PreviewState> = _preview.asStateFlow()

    private var ticker: Job? = null
    private var started = false
    private var settings = UserSettings()

    override fun start() {
        if (started) return
        started = true
        if (_torrents.value.isEmpty()) {
            _torrents.value = demoTorrents()
        }
        ticker = scope.launch {
            while (isActive) {
                delay(1000)
                tick()
            }
        }
    }

    override suspend fun stopGracefully() {
        ticker?.cancel()
        ticker = null
        started = false
    }

    override fun addMagnet(magnetUri: String, saveDir: File, paused: Boolean) {
        val hash = "fake-${Random.nextInt(100000, 999999)}"
        scope.launch {
            _preview.value = PreviewState.LoadingMetadata
            delay(1200)
            _preview.value = PreviewState.Ready(
                infoHash = hash,
                name = "Fake Magnet ${hash.takeLast(4)}",
                totalSize = 2_147_483_648L,
                files = listOf(
                    PreviewFile(0, "video.iso", 1_500_000_000L),
                    PreviewFile(1, "notes.pdf", 12_000_000L),
                    PreviewFile(2, "extra.epub", 6_000_000L)
                ),
                seeds = 24,
                peers = 6,
                freeSpaceBytes = 64_000_000_000L,
                savePath = saveDir.absolutePath
            )
        }
    }

    override fun addTorrentFile(torrentBytes: ByteArray, saveDir: File, paused: Boolean) {
        val hash = "fake-${Random.nextInt(100000, 999999)}"
        _preview.value = PreviewState.Ready(
            infoHash = hash,
            name = "Fake Torrent ${hash.takeLast(4)}",
            totalSize = 512_000_000L,
            files = listOf(
                PreviewFile(0, "archive.zip", 500_000_000L),
                PreviewFile(1, "readme.txt", 12_000L)
            ),
            seeds = 8,
            peers = 3,
            freeSpaceBytes = 64_000_000_000L,
            savePath = saveDir.absolutePath
        )
    }

    override fun confirmPreview(
        infoHash: String,
        selectedFiles: Map<Int, FilePriorityUi>,
        saveDir: File
    ) {
        val ready = _preview.value as? PreviewState.Ready ?: return
        val total = ready.files
            .filter { selectedFiles[it.index] != FilePriorityUi.SKIP }
            .sumOf { it.size }
            .coerceAtLeast(1L)

        val now = System.currentTimeMillis()
        val newTorrent = TorrentStateUi(
            infoHash = infoHash,
            name = ready.name,
            status = TorrentUiStatus.DOWNLOADING,
            pauseReason = null,
            progress = 0f,
            downloadedBytes = 0,
            totalBytes = total,
            downloadRate = 0,
            uploadRate = 0,
            etaSeconds = -1,
            peers = ready.peers,
            seeds = ready.seeds,
            ratio = 0.0,
            savePath = saveDir.absolutePath,
            addedAt = now
        )
        _torrents.value = _torrents.value + newTorrent
        _preview.value = PreviewState.Idle
    }

    override fun cancelPreview(infoHash: String) {
        _preview.value = PreviewState.Idle
    }

    override fun pauseTorrent(hash: String, reason: PauseReason) {
        updateTorrent(hash) { t ->
            val status = when (reason) {
                PauseReason.WIFI_POLICY -> TorrentUiStatus.WAITING_WIFI
                PauseReason.BATTERY_POLICY -> TorrentUiStatus.WAITING_BATTERY
                PauseReason.USER, PauseReason.SEEDING_STOP -> TorrentUiStatus.PAUSED
            }
            t.copy(
                status = status,
                pauseReason = reason,
                downloadRate = 0,
                uploadRate = 0
            )
        }
    }

    override fun resumeTorrent(hash: String, expectedReason: PauseReason?) {
        updateTorrent(hash) { t ->
            if (expectedReason != null && t.pauseReason != expectedReason) return@updateTorrent t
            t.copy(
                status = if (t.progress >= 1f) TorrentUiStatus.SEEDING else TorrentUiStatus.DOWNLOADING,
                pauseReason = null
            )
        }
    }

    override fun pauseActiveByPolicy(reason: PauseReason) {
        _torrents.value = _torrents.value.map { t ->
            val active = t.status == TorrentUiStatus.DOWNLOADING ||
                t.status == TorrentUiStatus.SEEDING ||
                t.status == TorrentUiStatus.CHECKING
            if (active && t.pauseReason == null) {
                val status = when (reason) {
                    PauseReason.WIFI_POLICY -> TorrentUiStatus.WAITING_WIFI
                    PauseReason.BATTERY_POLICY -> TorrentUiStatus.WAITING_BATTERY
                    else -> TorrentUiStatus.PAUSED
                }
                t.copy(
                    status = status,
                    pauseReason = reason,
                    downloadRate = 0,
                    uploadRate = 0
                )
            } else {
                t
            }
        }
    }

    override fun resumePolicyPaused(reason: PauseReason) {
        _torrents.value = _torrents.value.map { t ->
            if (t.pauseReason == reason) {
                t.copy(
                    status = if (t.progress >= 1f) TorrentUiStatus.SEEDING else TorrentUiStatus.DOWNLOADING,
                    pauseReason = null
                )
            } else {
                t
            }
        }
    }

    override fun removeTorrent(hash: String, deleteFiles: Boolean) {
        _torrents.value = _torrents.value.filterNot { it.infoHash == hash }
    }

    override fun forceRecheck(hash: String) {
        updateTorrent(hash) { t ->
            t.copy(status = TorrentUiStatus.CHECKING, pauseReason = null)
        }
    }

    override fun setFilePriority(hash: String, fileIndex: Int, priority: FilePriorityUi) {
        // В fake-движке достаточно no-op.
    }

    override fun addTracker(hash: String, url: String) {
        // В fake-движке достаточно no-op.
    }

    override fun observeDetail(hash: String): Flow<TorrentDetailUi> = flow {
        val base = _torrents.value.firstOrNull { it.infoHash == hash }
        if (base == null) {
            delay(100)
            return@flow
        }
        emit(
            TorrentDetailUi(
                state = base,
                infoHash = base.infoHash,
                savePath = base.savePath,
                totalTimeMs = 0,
                ratio = base.ratio,
                seedsConnected = base.seeds,
                seedsTotal = base.seeds + 10,
                peersConnected = base.peers,
                peersTotal = base.peers + 4,
                files = listOf(
                    FileStateUi(
                        index = 0,
                        path = "video.iso",
                        size = base.totalBytes,
                        downloadedBytes = base.downloadedBytes,
                        progress = base.progress,
                        priority = FilePriorityUi.NORMAL,
                        openable = base.progress >= 1f
                    )
                ),
                trackers = listOf(
                    TrackerUi(
                        url = "udp://tracker.example:1337/announce",
                        status = TrackerStatusUi.WORKING,
                        peers = base.peers
                    )
                ),
                peersList = listOf(
                    PeerUi(
                        endpoint = "203.0.113.10:6881",
                        client = "qBittorrent",
                        downloadRate = 0,
                        uploadRate = 0,
                        progress = base.progress,
                        flags = "uTP"
                    )
                )
            )
        )
    }

    override fun openFile(hash: String, fileIndex: Int): Uri {
        return Uri.parse("content://com.vap.pockettorrent.fileprovider/fake/$hash/$fileIndex")
    }

    override fun applyUserSettings(settings: UserSettings) {
        this.settings = settings
    }

    private fun updateTorrent(hash: String, transform: (TorrentStateUi) -> TorrentStateUi) {
        _torrents.value = _torrents.value.map { if (it.infoHash == hash) transform(it) else it }
    }

    private fun tick() {
        var totalDown = 0L
        var totalUp = 0L
        var active = 0

        _torrents.value = _torrents.value.map { t ->
            if (t.status == TorrentUiStatus.DOWNLOADING) {
                active++
                val speed = Random.nextLong(500_000L, 2_500_000L)
                val newDownloaded = (t.downloadedBytes + speed).coerceAtMost(t.totalBytes)
                val progress = if (t.totalBytes == 0L) 0f else newDownloaded.toFloat() / t.totalBytes
                totalDown += speed
                t.copy(
                    downloadedBytes = newDownloaded,
                    progress = progress,
                    downloadRate = speed,
                    uploadRate = Random.nextLong(50_000L, 400_000L),
                    etaSeconds = if (speed > 0) (t.totalBytes - newDownloaded) / speed else -1,
                    status = if (progress >= 1f) TorrentUiStatus.SEEDING else TorrentUiStatus.DOWNLOADING,
                    completedAt = if (progress >= 1f) System.currentTimeMillis() else t.completedAt
                )
            } else if (t.status == TorrentUiStatus.SEEDING) {
                active++
                val up = Random.nextLong(100_000L, 700_000L)
                totalUp += up
                t.copy(
                    downloadRate = 0,
                    uploadRate = up,
                    ratio = t.ratio + 0.001
                )
            } else {
                t
            }
        }

        _totalStats.value = SessionStatsUi(
            downloadRate = totalDown,
            uploadRate = totalUp,
            activeCount = active,
            totalCount = _torrents.value.size
        )
    }

    private fun demoTorrents(): List<TorrentStateUi> {
        val now = System.currentTimeMillis()
        return listOf(
            TorrentStateUi(
                infoHash = "demo-ubuntu",
                name = "Ubuntu 24.04.1 LTS Desktop",
                status = TorrentUiStatus.DOWNLOADING,
                progress = 0.74f,
                downloadedBytes = 4_300_000_000L,
                totalBytes = 5_800_000_000L,
                downloadRate = 1_500_000L,
                uploadRate = 200_000L,
                etaSeconds = 100,
                peers = 8,
                seeds = 42,
                ratio = 0.12,
                savePath = "/storage/emulated/0/Download/Torrents",
                addedAt = now - 600_000L
            ),
            TorrentStateUi(
                infoHash = "demo-space",
                name = "Космос: Пространство и время",
                status = TorrentUiStatus.SEEDING,
                progress = 1f,
                downloadedBytes = 18_400_000_000L,
                totalBytes = 18_400_000_000L,
                downloadRate = 0,
                uploadRate = 350_000L,
                etaSeconds = -1,
                peers = 12,
                seeds = 30,
                ratio = 1.84,
                savePath = "/storage/emulated/0/Download/Torrents",
                addedAt = now - 3_600_000L,
                completedAt = now - 1_200_000L
            ),
            TorrentStateUi(
                infoHash = "demo-blender",
                name = "Blender 4.3 Studio Assets",
                status = TorrentUiStatus.WAITING_WIFI,
                pauseReason = PauseReason.WIFI_POLICY,
                progress = 0.38f,
                downloadedBytes = 1_200_000_000L,
                totalBytes = 3_200_000_000L,
                downloadRate = 0,
                uploadRate = 0,
                etaSeconds = -1,
                peers = 0,
                seeds = 0,
                ratio = 0.0,
                savePath = "/storage/emulated/0/Download/Torrents",
                addedAt = now - 900_000L
            )
        )
    }
}
