package com.vap.pockettorrent.ui.detail

import android.net.Uri
import com.vap.pockettorrent.data.prefs.UserSettings
import com.vap.pockettorrent.p2p.TorrentEngineApi
import com.vap.pockettorrent.p2p.model.FilePriorityUi
import com.vap.pockettorrent.p2p.model.FileStateUi
import com.vap.pockettorrent.p2p.model.PauseReason
import com.vap.pockettorrent.p2p.model.PeerUi
import com.vap.pockettorrent.p2p.model.PreviewState
import com.vap.pockettorrent.p2p.model.SessionStatsUi
import com.vap.pockettorrent.p2p.model.TorrentDetailUi
import com.vap.pockettorrent.p2p.model.TorrentStateUi
import com.vap.pockettorrent.p2p.model.TorrentUiStatus
import com.vap.pockettorrent.p2p.model.TrackerStatusUi
import com.vap.pockettorrent.p2p.model.TrackerUi
import com.vap.pockettorrent.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class DetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `state starts on overview tab and loads detail`() = runTest {
        val engine = TestEngine(detail())
        val viewModel = DetailViewModel("hash", engine)

        assertEquals(DetailTab.OVERVIEW, viewModel.uiState.value.tab)
        assertEquals("hash", viewModel.uiState.value.detail?.infoHash)
        assertFalse(viewModel.uiState.value.isLoading)
        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun `select tab switches overview files and trackers`() = runTest {
        val viewModel = DetailViewModel("hash", TestEngine(detail()))

        viewModel.onEvent(DetailEvent.SelectTab(DetailTab.FILES))
        assertEquals(DetailTab.FILES, viewModel.uiState.value.tab)

        viewModel.onEvent(DetailEvent.SelectTab(DetailTab.TRACKERS))
        assertEquals(DetailTab.TRACKERS, viewModel.uiState.value.tab)

        viewModel.onEvent(DetailEvent.SelectTab(DetailTab.OVERVIEW))
        assertEquals(DetailTab.OVERVIEW, viewModel.uiState.value.tab)
    }

    @Test
    fun `copy hash emits clipboard effect`() = runTest {
        val viewModel = DetailViewModel("hash", TestEngine(detail()))
        val effect = async { viewModel.effects.first() }

        viewModel.onEvent(DetailEvent.CopyHash)

        assertEquals(DetailEffect.CopyText("hash"), effect.await())
    }

    @Test
    fun `manual resume passes explicit user reason`() = runTest {
        val engine = TestEngine(detail())
        val viewModel = DetailViewModel("hash", engine)

        viewModel.onEvent(DetailEvent.Resume)

        assertEquals("hash", engine.resumedHash)
        assertEquals(PauseReason.USER, engine.resumedReason)
        assertTrue(engine.started)
    }

    @Test
    fun `recheck and file priority delegate to engine`() = runTest {
        val engine = TestEngine(detail())
        val viewModel = DetailViewModel("hash", engine)

        viewModel.onEvent(DetailEvent.Recheck)
        viewModel.onEvent(
            DetailEvent.SetFilePriority(2, FilePriorityUi.HIGH)
        )

        assertEquals("hash", engine.recheckedHash)
        assertEquals(2, engine.priorityChange?.first)
        assertEquals(FilePriorityUi.HIGH, engine.priorityChange?.second)
    }

    @Test
    fun `invalid tracker is rejected and valid tracker is added`() = runTest {
        val engine = TestEngine(detail())
        val viewModel = DetailViewModel("hash", engine)
        val message = async { viewModel.effects.first() }

        viewModel.onEvent(DetailEvent.AddTracker("not a tracker"))

        assertEquals(
            DetailEffect.Message("Некорректный адрес трекера"),
            message.await()
        )
        assertTrue(engine.trackersAdded.isEmpty())

        viewModel.onEvent(DetailEvent.AddTracker("udp://tracker.example:1337/announce"))
        assertEquals(
            listOf("udp://tracker.example:1337/announce"),
            engine.trackersAdded
        )
    }

    @Test
    fun `open action is disabled for unfinished torrent without completed files`() = runTest {
        val viewModel = DetailViewModel(
            "hash",
            TestEngine(
                detail(
                    status = TorrentUiStatus.DOWNLOADING,
                    progress = 0.5f,
                    files = listOf(file(0, progress = 0.5f))
                )
            )
        )

        val decision = DetailRules.openDecision(viewModel.uiState.value.detail)

        assertFalse(decision.enabled)
        assertEquals(
            DetailRules.FILE_NOT_READY_HINT,
            decision.hint
        )
    }

    @Test
    fun `delete delegates and closes screen`() = runTest {
        val engine = TestEngine(detail())
        val deleted = mutableListOf<String>()
        val viewModel = DetailViewModel(
            "hash",
            engine,
            deleteFromStore = { deleted += it }
        )
        val effect = async { viewModel.effects.first() }

        viewModel.onEvent(DetailEvent.Delete(deleteFiles = true))

        assertEquals(DetailEffect.Close, effect.await())
        assertEquals("hash", engine.removedHash)
        assertEquals(true, engine.removeFiles)
        assertEquals(listOf("hash"), deleted)
    }

    private fun detail(
        progress: Float = 1f,
        status: TorrentUiStatus = TorrentUiStatus.COMPLETED,
        files: List<FileStateUi> = listOf(file(0))
    ) = TorrentDetailUi(
        state = TorrentStateUi(
            infoHash = "hash",
            name = "Sintel",
            status = status,
            pauseReason = null,
            progress = progress,
            downloadedBytes = 100,
            totalBytes = 100,
            downloadRate = 0,
            uploadRate = 0,
            etaSeconds = -1,
            peers = 1,
            seeds = 1,
            ratio = 1.0,
            savePath = "/tmp",
            addedAt = 0L
        ),
        infoHash = "hash",
        savePath = "/tmp",
        totalTimeMs = 1_000L,
        ratio = 1.0,
        seedsConnected = 1,
        seedsTotal = 5,
        peersConnected = 1,
        peersTotal = 3,
        files = files,
        trackers = listOf(
            TrackerUi(
                "udp://tracker.example:1337/announce",
                TrackerStatusUi.WORKING,
                peers = 1
            )
        ),
        peersList = listOf(
            PeerUi("203.0.113.10:6881", "qBittorrent", 0, 0, 1f, "uTP")
        )
    )

    private fun file(
        index: Int,
        progress: Float = 1f,
        size: Long = 100L,
        openable: Boolean = true
    ) = FileStateUi(
        index = index,
        path = "file$index.bin",
        size = size,
        downloadedBytes = (size * progress).toLong(),
        progress = progress,
        priority = FilePriorityUi.NORMAL,
        openable = openable
    )
}

private class TestEngine(
    private val detail: TorrentDetailUi
) : TorrentEngineApi {

    override val torrents = MutableStateFlow<List<TorrentStateUi>>(emptyList())
    override val totalStats = MutableStateFlow(SessionStatsUi())
    override val preview = MutableStateFlow<PreviewState>(PreviewState.Idle)

    var started = false
    var resumedHash: String? = null
    var resumedReason: PauseReason? = null
    var recheckedHash: String? = null
    var priorityChange: Pair<Int, FilePriorityUi>? = null
    val trackersAdded = mutableListOf<String>()
    var removedHash: String? = null
    var removeFiles: Boolean? = null

    override fun start() {
        started = true
    }

    override suspend fun stopGracefully() = Unit

    override fun addMagnet(magnetUri: String, saveDir: File, paused: Boolean) = Unit
    override fun addTorrentFile(
        torrentBytes: ByteArray,
        saveDir: File,
        paused: Boolean
    ) = Unit

    override fun confirmPreview(
        infoHash: String,
        selectedFiles: Map<Int, FilePriorityUi>,
        saveDir: File
    ) = Unit

    override fun cancelPreview(infoHash: String) = Unit
    override fun pauseTorrent(hash: String, reason: PauseReason) = Unit

    override fun resumeTorrent(hash: String, expectedReason: PauseReason) {
        resumedHash = hash
        resumedReason = expectedReason
    }

    override fun pauseActiveByPolicy(reason: PauseReason) = Unit
    override fun resumePolicyPaused(reason: PauseReason) = Unit

    override fun removeTorrent(hash: String, deleteFiles: Boolean) {
        removedHash = hash
        removeFiles = deleteFiles
    }

    override fun forceRecheck(hash: String) {
        recheckedHash = hash
    }

    override fun setFilePriority(
        hash: String,
        fileIndex: Int,
        priority: FilePriorityUi
    ) {
        priorityChange = fileIndex to priority
    }

    override fun addTracker(hash: String, url: String) {
        trackersAdded += url
    }

    override fun observeDetail(hash: String): Flow<TorrentDetailUi> =
        flowOf(detail)

    override fun openFile(hash: String, fileIndex: Int): Uri =
        error("openFile is not used in this test")

    override fun applyUserSettings(settings: UserSettings) = Unit
}
