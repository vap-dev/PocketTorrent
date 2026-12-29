package com.vap.pockettorrent.ui.downloads

import com.vap.pockettorrent.p2p.model.PauseReason
import com.vap.pockettorrent.p2p.model.TorrentStateUi
import com.vap.pockettorrent.p2p.model.TorrentUiStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadsFilterTest {

    @Test
    fun allReturnsEveryTorrent() {
        val torrents = listOf(
            torrent("downloading", TorrentUiStatus.DOWNLOADING),
            torrent("paused", TorrentUiStatus.PAUSED, PauseReason.USER),
            torrent("completed", TorrentUiStatus.COMPLETED)
        )

        assertEquals(torrents, filterTorrents(torrents, DownloadsFilter.ALL))
    }

    @Test
    fun downloadingIncludesDownloadingCheckingAndSeeding() {
        val torrents = listOf(
            torrent("downloading", TorrentUiStatus.DOWNLOADING),
            torrent("checking", TorrentUiStatus.CHECKING),
            torrent("seeding", TorrentUiStatus.SEEDING),
            torrent("paused", TorrentUiStatus.PAUSED, PauseReason.USER)
        )

        assertEquals(
            listOf("downloading", "checking", "seeding"),
            filterTorrents(torrents, DownloadsFilter.DOWNLOADING).map { it.infoHash }
        )
    }

    @Test
    fun completedIncludesCompletedAndSeedingStopOnly() {
        val torrents = listOf(
            torrent("completed", TorrentUiStatus.COMPLETED),
            torrent("seedingStop", TorrentUiStatus.PAUSED, PauseReason.SEEDING_STOP),
            torrent("userPaused", TorrentUiStatus.PAUSED, PauseReason.USER)
        )

        assertEquals(
            listOf("completed", "seedingStop"),
            filterTorrents(torrents, DownloadsFilter.COMPLETED).map { it.infoHash }
        )
    }

    private fun torrent(
        hash: String,
        status: TorrentUiStatus,
        pauseReason: PauseReason? = null
    ) = TorrentStateUi(
        infoHash = hash,
        name = hash,
        status = status,
        pauseReason = pauseReason,
        progress = 0f,
        downloadedBytes = 0L,
        totalBytes = 0L,
        downloadRate = 0L,
        uploadRate = 0L,
        etaSeconds = -1L,
        peers = 0,
        seeds = 0,
        ratio = 0.0,
        savePath = "",
        addedAt = 0L,
        completedAt = null
    )
}
