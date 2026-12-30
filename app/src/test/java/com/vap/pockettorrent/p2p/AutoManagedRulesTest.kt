package com.vap.pockettorrent.p2p

import com.vap.pockettorrent.p2p.model.PauseReason
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Пауза, выставленная приложением, обязана выводить раздачу из авто-очереди
 * libtorrent, чтобы авто-менеджер не снял её (USER, SEEDING_STOP и
 * policy-паузы). Возобновление возвращает раздачу в очередь.
 */
class AutoManagedRulesTest {

    @Test
    fun `every pause reason clears auto-managed so the auto-manager cannot resume it`() {
        for (reason in PauseReason.values()) {
            assertTrue(
                "Пауза $reason должна снимать AUTO_MANAGED",
                AutoManagedRules.clearOnPause(reason)
            )
        }
    }

    @Test
    fun `manual USER pause clears auto-managed`() {
        assertTrue(AutoManagedRules.clearOnPause(PauseReason.USER))
    }

    @Test
    fun `policy pauses clear auto-managed`() {
        assertTrue(AutoManagedRules.clearOnPause(PauseReason.WIFI_POLICY))
        assertTrue(AutoManagedRules.clearOnPause(PauseReason.BATTERY_POLICY))
    }

    @Test
    fun `seeding stop clears auto-managed`() {
        assertTrue(AutoManagedRules.clearOnPause(PauseReason.SEEDING_STOP))
    }

    @Test
    fun `resume restores auto-managed so queue limits apply again`() {
        assertTrue(AutoManagedRules.restoreOnResume())
    }
}
