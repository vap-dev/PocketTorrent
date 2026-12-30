package com.vap.pockettorrent.p2p

import com.vap.pockettorrent.p2p.model.PauseReason
import org.junit.Assert.assertEquals
import org.junit.Test

class SeedingStopRulesTest {

    @Test
    fun `restored completed seeding is paused when autoStop is enabled`() {
        assertEquals(
            SeedingStopAction.PAUSE,
            decide()
        )
    }

    @Test
    fun `stale SEEDING_STOP on active handle is re-paused`() {
        assertEquals(
            SeedingStopAction.PAUSE,
            decide(currentReason = PauseReason.SEEDING_STOP)
        )
    }

    @Test
    fun `stale SEEDING_STOP is cleared when autoStop no longer applies`() {
        assertEquals(
            SeedingStopAction.CLEAR_STALE_REASON,
            decide(
                autoStopSeeding = false,
                currentReason = PauseReason.SEEDING_STOP
            )
        )
    }

    @Test
    fun `manual resume suppresses autoStop until suppression is reset`() {
        assertEquals(
            SeedingStopAction.NONE,
            decide(
                currentReason = null,
                autoStopSuppressed = true
            )
        )
    }

    @Test
    fun `paused handle is never auto-stopped`() {
        assertEquals(
            SeedingStopAction.NONE,
            decide(paused = true)
        )
        assertEquals(
            SeedingStopAction.NONE,
            decide(
                paused = true,
                currentReason = PauseReason.SEEDING_STOP
            )
        )
    }

    @Test
    fun `ratio limit pauses an active seeding torrent`() {
        assertEquals(
            SeedingStopAction.PAUSE,
            decide(
                autoStopSeeding = false,
                ratio = 2.0,
                ratioLimit = 2.0
            )
        )
    }

    @Test
    fun `ratio below limit does not auto-stop`() {
        assertEquals(
            SeedingStopAction.NONE,
            decide(
                autoStopSeeding = false,
                ratio = 1.99,
                ratioLimit = 2.0
            )
        )
    }

    @Test
    fun `active handle with another pause reason is not touched`() {
        assertEquals(
            SeedingStopAction.NONE,
            decide(currentReason = PauseReason.USER)
        )
    }

    @Test
    fun `not finished torrent is not auto-stopped even with autoStop enabled`() {
        assertEquals(
            SeedingStopAction.NONE,
            decide(finished = false)
        )
    }

    private fun decide(
        paused: Boolean = false,
        finished: Boolean = true,
        seeding: Boolean = true,
        autoStopSeeding: Boolean = true,
        ratio: Double = 0.0,
        ratioLimit: Double = 0.0,
        currentReason: PauseReason? = null,
        autoStopSuppressed: Boolean = false
    ): SeedingStopAction = SeedingStopRules.decide(
        paused = paused,
        finished = finished,
        seeding = seeding,
        autoStopSeeding = autoStopSeeding,
        ratio = ratio,
        ratioLimit = ratioLimit,
        currentReason = currentReason,
        autoStopSuppressed = autoStopSuppressed
    )
}
