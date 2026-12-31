package com.vap.pockettorrent.p2p

import com.vap.pockettorrent.p2p.model.PauseReason
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PauseReasonRulesTest {

    @Test
    fun `USER resume clears SEEDING_STOP`() {
        assertTrue(PauseReasonRules.canResume(PauseReason.SEEDING_STOP, PauseReason.USER))
        assertTrue(PauseReasonRules.canResume(PauseReason.USER, PauseReason.USER))
    }

    @Test
    fun `USER resume does not clear policy pauses`() {
        assertFalse(PauseReasonRules.canResume(PauseReason.WIFI_POLICY, PauseReason.USER))
        assertFalse(PauseReasonRules.canResume(PauseReason.BATTERY_POLICY, PauseReason.USER))
    }

    @Test
    fun `UI manual resume uses USER and keeps policy pauses`() {
        assertFalse(PauseReasonRules.canResume(PauseReason.WIFI_POLICY, PauseReason.USER))
        assertFalse(PauseReasonRules.canResume(PauseReason.BATTERY_POLICY, PauseReason.USER))
        assertTrue(PauseReasonRules.canResume(PauseReason.SEEDING_STOP, PauseReason.USER))
        assertTrue(PauseReasonRules.canResume(PauseReason.USER, PauseReason.USER))
    }

    @Test
    fun `default USER resume clears manual pause and seeding stop only`() {
        assertTrue(PauseReasonRules.canResume(PauseReason.USER, PauseReason.USER))
        assertTrue(PauseReasonRules.canResume(PauseReason.SEEDING_STOP, PauseReason.USER))
        assertFalse(PauseReasonRules.canResume(PauseReason.WIFI_POLICY, PauseReason.USER))
        assertFalse(PauseReasonRules.canResume(PauseReason.BATTERY_POLICY, PauseReason.USER))
    }

    @Test
    fun `explicit reason clears only the same reason`() {
        assertTrue(PauseReasonRules.canResume(PauseReason.WIFI_POLICY, PauseReason.WIFI_POLICY))
        assertFalse(PauseReasonRules.canResume(PauseReason.SEEDING_STOP, PauseReason.WIFI_POLICY))
    }

    @Test
    fun `manual resume clears stale null pause`() {
        assertTrue(PauseReasonRules.canResume(null, PauseReason.USER))
    }

    @Test
    fun `policy does not resume stale null pause`() {
        assertFalse(PauseReasonRules.canResume(null, PauseReason.WIFI_POLICY))
        assertFalse(PauseReasonRules.canResume(null, PauseReason.BATTERY_POLICY))
        assertFalse(PauseReasonRules.canResume(null, PauseReason.SEEDING_STOP))
    }

    @Test
    fun `stale SEEDING_STOP can be replaced by any policy or manual pause`() {
        for (requested in PauseReason.values()) {
            assertTrue(
                "Ожидалось, что $requested заменит stale SEEDING_STOP",
                PauseReasonRules.canPauseByPolicy(
                    active = true,
                    finished = true,
                    seeding = true,
                    existing = PauseReason.SEEDING_STOP,
                    requested = requested
                )
            )
        }
    }

    @Test
    fun `USER pause is protected from policies`() {
        assertFalse(
            PauseReasonRules.canPauseByPolicy(
                active = true,
                finished = false,
                seeding = false,
                existing = PauseReason.USER,
                requested = PauseReason.WIFI_POLICY
            )
        )
        assertFalse(
            PauseReasonRules.canPauseByPolicy(
                active = true,
                finished = false,
                seeding = false,
                existing = PauseReason.USER,
                requested = PauseReason.BATTERY_POLICY
            )
        )
        assertTrue(
            PauseReasonRules.canPauseByPolicy(
                active = true,
                finished = false,
                seeding = false,
                existing = PauseReason.USER,
                requested = PauseReason.USER
            )
        )
    }

    @Test
    fun `policy pause is allowed only for active handles that are still seeded or downloading`() {
        assertFalse(
            PauseReasonRules.canPauseByPolicy(
                active = false,
                finished = false,
                seeding = false,
                existing = null,
                requested = PauseReason.WIFI_POLICY
            )
        )
        assertFalse(
            PauseReasonRules.canPauseByPolicy(
                active = true,
                finished = true,
                seeding = false,
                existing = null,
                requested = PauseReason.WIFI_POLICY
            )
        )
        assertTrue(
            PauseReasonRules.canPauseByPolicy(
                active = true,
                finished = true,
                seeding = true,
                existing = null,
                requested = PauseReason.WIFI_POLICY
            )
        )
    }

    @Test
    fun `exit pauses active downloads and active seeding`() {
        assertTrue(
            PauseReasonRules.shouldPauseOnExit(
                paused = false,
                finished = false,
                seeding = false,
                existing = null
            )
        )
        assertTrue(
            PauseReasonRules.shouldPauseOnExit(
                paused = false,
                finished = true,
                seeding = true,
                existing = null
            )
        )
    }

    @Test
    fun `exit leaves completed non-seeding tasks completed`() {
        assertFalse(
            PauseReasonRules.shouldPauseOnExit(
                paused = false,
                finished = true,
                seeding = false,
                existing = null
            )
        )
    }

    @Test
    fun `exit does not overwrite already paused or policy-paused tasks`() {
        assertFalse(
            PauseReasonRules.shouldPauseOnExit(
                paused = true,
                finished = false,
                seeding = false,
                existing = null
            )
        )
        assertFalse(
            PauseReasonRules.shouldPauseOnExit(
                paused = false,
                finished = false,
                seeding = false,
                existing = PauseReason.WIFI_POLICY
            )
        )
        assertFalse(
            PauseReasonRules.shouldPauseOnExit(
                paused = false,
                finished = false,
                seeding = false,
                existing = PauseReason.BATTERY_POLICY
            )
        )
    }
}
