package com.vap.pockettorrent.p2p

import org.junit.Assert.assertEquals
import org.junit.Test

class TorrentDurationRulesTest {

    @Test
    fun activeDurationIsAlreadyMilliseconds() {
        assertEquals(68_000L, TorrentDurationRules.activeTimeMillis(68_000L))
        assertEquals(3_600_000L, TorrentDurationRules.activeTimeMillis(3_600_000L))
    }

    @Test
    fun negativeDurationIsClampedToZero() {
        assertEquals(0L, TorrentDurationRules.activeTimeMillis(-1L))
    }
}
