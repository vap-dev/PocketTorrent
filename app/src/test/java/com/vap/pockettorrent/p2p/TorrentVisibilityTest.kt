package com.vap.pockettorrent.p2p

import com.vap.pockettorrent.p2p.model.TorrentStateUi
import com.vap.pockettorrent.p2p.model.TorrentUiStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class TorrentVisibilityTest {

    @Test
    fun hidesOnlyCurrentPreviewUntilConfirmed() {
        val preview = torrent("preview")
        val other = torrent("other")
        val torrents = listOf(preview, other)

        assertEquals(listOf(other), TorrentVisibility.visible(torrents, "preview"))
        assertEquals(torrents, TorrentVisibility.visible(torrents, null))
    }

    private fun torrent(hash: String): TorrentStateUi = TorrentStateUi(
        infoHash = hash,
        name = hash,
        status = TorrentUiStatus.DOWNLOADING,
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
        addedAt = 0L
    )
}
