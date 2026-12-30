package com.vap.pockettorrent.ui.detail

import com.vap.pockettorrent.p2p.model.FilePriorityUi
import com.vap.pockettorrent.p2p.model.FileStateUi
import com.vap.pockettorrent.p2p.model.TorrentDetailUi
import com.vap.pockettorrent.p2p.model.TorrentStateUi
import com.vap.pockettorrent.p2p.model.TorrentUiStatus
import com.vap.pockettorrent.ui.format.TorrentStatusText
import com.vap.pockettorrent.p2p.model.PauseReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DetailRulesTest {

    @Test
    fun `completed torrent with one file opens file`() {
        val decision = DetailRules.openDecision(
            detail(status = TorrentUiStatus.COMPLETED, files = listOf(file(0)))
        )

        assertTrue(decision.enabled)
        assertEquals(OpenAction.OpenFile(0), decision.action)
        assertNull(decision.hint)
    }

    @Test
    fun `completed torrent with several files offers choice`() {
        val decision = DetailRules.openDecision(
            detail(
                status = TorrentUiStatus.COMPLETED,
                files = listOf(file(0), file(1))
            )
        )

        assertTrue(decision.enabled)
        assertEquals(OpenAction.Choose(listOf(0, 1)), decision.action)
    }

    @Test
    fun `unfinished torrent with one completed file opens that file`() {
        val decision = DetailRules.openDecision(
            detail(
                status = TorrentUiStatus.DOWNLOADING,
                progress = 0.5f,
                files = listOf(
                    file(0, progress = 1f),
                    file(1, progress = 0.2f)
                )
            )
        )

        assertEquals(OpenAction.OpenFile(0), decision.action)
    }

    @Test
    fun `unfinished torrent with several completed files offers choice`() {
        val decision = DetailRules.openDecision(
            detail(
                status = TorrentUiStatus.DOWNLOADING,
                progress = 0.5f,
                files = listOf(
                    file(0, progress = 1f),
                    file(1, progress = 1f),
                    file(2, progress = 0.2f)
                )
            )
        )

        assertEquals(OpenAction.Choose(listOf(0, 1)), decision.action)
    }

    @Test
    fun `unfinished torrent without completed files is disabled`() {
        val decision = DetailRules.openDecision(
            detail(
                status = TorrentUiStatus.DOWNLOADING,
                progress = 0.25f,
                files = listOf(file(0, progress = 0.25f))
            )
        )

        assertFalse(decision.enabled)
        assertEquals(OpenAction.Disabled, decision.action)
        assertEquals("Файл ещё не скачан", decision.hint)
    }

    @Test
    fun `skipped files are not offered for opening`() {
        val decision = DetailRules.openDecision(
            detail(
                status = TorrentUiStatus.DOWNLOADING,
                progress = 0.5f,
                files = listOf(
                    file(0, progress = 1f, openable = false),
                    file(1, progress = 0.5f)
                )
            )
        )

        assertFalse(decision.enabled)
        assertEquals(OpenAction.Disabled, decision.action)
    }

    @Test
    fun `pause reason text handles null and wifi policy`() {
        assertEquals("—", TorrentStatusText.pauseReasonLabel(null))
        assertEquals(
            "Политика Wi-Fi",
            TorrentStatusText.pauseReasonLabel(PauseReason.WIFI_POLICY)
        )
        assertEquals(
            "Пауза пользователя",
            TorrentStatusText.pauseReasonLabel(PauseReason.USER)
        )
        assertEquals(
            "Политика батареи",
            TorrentStatusText.pauseReasonLabel(PauseReason.BATTERY_POLICY)
        )
        assertEquals(
            "Автостоп раздачи",
            TorrentStatusText.pauseReasonLabel(PauseReason.SEEDING_STOP)
        )
    }

    @Test
    fun `seeding status is named razdacha`() {
        assertEquals("Раздача", TorrentStatusText.statusLabel(TorrentUiStatus.SEEDING))
    }

    @Test
    fun `unknown total seed and peer counts are shown as dash`() {
        assertEquals("0 (—)", DetailRules.connectedTotalText(0, -1))
        assertEquals("3 (12)", DetailRules.connectedTotalText(3, 12))
    }

    @Test
    fun `tracker url validation accepts standard tracker schemes`() {
        assertTrue(DetailRules.isValidTrackerUrl("udp://tracker.example:1337/announce"))
        assertTrue(DetailRules.isValidTrackerUrl("https://tracker.example/announce"))
        assertFalse(DetailRules.isValidTrackerUrl("ftp://tracker.example/announce"))
        assertFalse(DetailRules.isValidTrackerUrl("udp://tracker.example/announce"))
        assertFalse(DetailRules.isValidTrackerUrl("not a url"))
    }

    private fun detail(
        status: TorrentUiStatus,
        progress: Float = if (status == TorrentUiStatus.COMPLETED) 1f else 0.5f,
        files: List<FileStateUi>
    ) = TorrentDetailUi(
        state = TorrentStateUi(
            infoHash = "hash",
            name = "Sintel",
            status = status,
            progress = progress,
            downloadedBytes = 0,
            totalBytes = 0,
            downloadRate = 0,
            uploadRate = 0,
            etaSeconds = -1,
            peers = 0,
            seeds = 0,
            ratio = 0.0,
            savePath = "/tmp",
            addedAt = 0L
        ),
        infoHash = "hash",
        savePath = "/tmp",
        totalTimeMs = 0,
        ratio = 0.0,
        seedsConnected = 0,
        seedsTotal = 0,
        peersConnected = 0,
        peersTotal = 0,
        files = files,
        trackers = emptyList(),
        peersList = emptyList()
    )

    private fun file(
        index: Int,
        progress: Float = 1f,
        openable: Boolean = true
    ) = FileStateUi(
        index = index,
        path = "file$index.bin",
        size = 100,
        downloadedBytes = (100 * progress).toLong(),
        progress = progress,
        priority = FilePriorityUi.NORMAL,
        openable = openable
    )
}
