package com.vap.pockettorrent.p2p

import com.vap.pockettorrent.p2p.model.PauseReason
import com.vap.pockettorrent.p2p.model.TorrentUiStatus
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Вызов resumeTorrent(hash) без явной причины использует дефолт USER:
 * policy-пауза не снимается, ручная пауза и SEEDING_STOP снимаются.
 */
class ManualResumeDefaultReasonTest {

    @Test
    fun `omitted reason does not clear policy pauses`() = runBlocking {
        val engine = FakeTorrentEngine()
        engine.start()
        engine.stopGracefully()

        for ((reason, status) in listOf(
            PauseReason.WIFI_POLICY to TorrentUiStatus.WAITING_WIFI,
            PauseReason.BATTERY_POLICY to TorrentUiStatus.WAITING_BATTERY
        )) {
            engine.pauseTorrent("demo-space", reason)
            engine.resumeTorrent("demo-space")
            val torrent = engine.torrents.value.first { it.infoHash == "demo-space" }
            assertEquals(reason, torrent.pauseReason)
            assertEquals(status, torrent.status)
        }
    }

    @Test
    fun `omitted reason clears USER pause and SEEDING_STOP`() = runBlocking {
        val engine = FakeTorrentEngine()
        engine.start()
        engine.stopGracefully()

        for (reason in listOf(PauseReason.USER, PauseReason.SEEDING_STOP)) {
            engine.pauseTorrent("demo-space", reason)
            engine.resumeTorrent("demo-space")
            val torrent = engine.torrents.value.first { it.infoHash == "demo-space" }
            assertNull(torrent.pauseReason)
            assertEquals(TorrentUiStatus.SEEDING, torrent.status)
        }
    }
}
