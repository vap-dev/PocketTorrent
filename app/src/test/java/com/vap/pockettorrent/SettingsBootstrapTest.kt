package com.vap.pockettorrent

import com.vap.pockettorrent.data.prefs.UserSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * P1-фикс: при старте движок получает персистентные настройки из репозитория,
 * а не дефолтный UserSettings().
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsBootstrapTest {

    @Test
    fun `run applies persisted settings not defaults`() = runTest {
        val persisted = UserSettings(
            autoStopSeeding = false,
            wifiOnly = false,
            dht = false,
            pex = false,
            downloadLimitBytes = 42L,
            ratioLimit = 2.5,
        )
        var applied: UserSettings? = null

        SettingsBootstrap(flowOf(persisted)) { applied = it }.run()

        assertEquals(persisted, applied)
        assertNotEquals(UserSettings(), applied)
    }

    @Test
    fun `run applies defaults when repository has only defaults`() = runTest {
        var applied: UserSettings? = null

        SettingsBootstrap(flowOf(UserSettings())) { applied = it }.run()

        assertEquals(UserSettings(), applied)
    }
}
