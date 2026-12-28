package com.vap.pockettorrent.data.prefs

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Нормализация UserSettings (CONTRACTS.md 11).
 */
class UserSettingsTest {

    @Test
    fun `normalized clamps batteryThreshold to 5 through 50`() {
        assertEquals(5, UserSettings(batteryThreshold = 0).normalized().batteryThreshold)
        assertEquals(5, UserSettings(batteryThreshold = 1).normalized().batteryThreshold)
        assertEquals(20, UserSettings(batteryThreshold = 20).normalized().batteryThreshold)
        assertEquals(50, UserSettings(batteryThreshold = 50).normalized().batteryThreshold)
        assertEquals(50, UserSettings(batteryThreshold = 99).normalized().batteryThreshold)
    }

    @Test
    fun `normalized clamps ratioLimit and limits to non-negative`() {
        val s = UserSettings(
            ratioLimit = -1.5,
            downloadLimitBytes = -100,
            uploadLimitBytes = -1,
        ).normalized()
        assertEquals(0.0, s.ratioLimit, 0.0)
        assertEquals(0L, s.downloadLimitBytes)
        assertEquals(0L, s.uploadLimitBytes)
    }

    @Test
    fun `normalized keeps positive ratioLimit and limits`() {
        val s = UserSettings(
            ratioLimit = 2.5,
            downloadLimitBytes = 1024,
            uploadLimitBytes = 512,
        ).normalized()
        assertEquals(2.5, s.ratioLimit, 0.0)
        assertEquals(1024L, s.downloadLimitBytes)
        assertEquals(512L, s.uploadLimitBytes)
    }

    @Test
    fun `normalized clamps cacheSizeBlocks to 512 through 2048`() {
        assertEquals(512, UserSettings(cacheSizeBlocks = 0).normalized().cacheSizeBlocks)
        assertEquals(512, UserSettings(cacheSizeBlocks = 100).normalized().cacheSizeBlocks)
        assertEquals(1024, UserSettings(cacheSizeBlocks = 1024).normalized().cacheSizeBlocks)
        assertEquals(2048, UserSettings(cacheSizeBlocks = 2048).normalized().cacheSizeBlocks)
        assertEquals(2048, UserSettings(cacheSizeBlocks = 9999).normalized().cacheSizeBlocks)
    }

    @Test
    fun `normalized does not touch other fields`() {
        val s = UserSettings(
            wifiOnly = false,
            autoStopSeeding = false,
            chargingOnly = true,
            maxActiveDownloads = 0,
            maxActiveSeeds = 0,
            dht = false,
            pex = false,
            lpd = false,
            utp = false,
            encryption = false,
            autoMoveCompleted = true,
            defaultSavePath = "/sdcard/torrents",
            completedMovePath = "/sdcard/complete",
        ).normalized()
        assertEquals(false, s.wifiOnly)
        assertEquals(false, s.autoStopSeeding)
        assertEquals(true, s.chargingOnly)
        // maxActiveDownloads coerced to >= 1 (см. UserSettings.normalized)
        assertEquals(1, s.maxActiveDownloads)
        assertEquals(0, s.maxActiveSeeds)
        assertEquals(false, s.dht)
        assertEquals(false, s.pex)
        assertEquals(false, s.lpd)
        assertEquals(false, s.utp)
        assertEquals(false, s.encryption)
        assertEquals(true, s.autoMoveCompleted)
        assertEquals("/sdcard/torrents", s.defaultSavePath)
        assertEquals("/sdcard/complete", s.completedMovePath)
    }

    @Test
    fun `default settings are already normalized`() {
        val defaults = UserSettings()
        assertEquals(defaults, defaults.normalized())
    }
}
