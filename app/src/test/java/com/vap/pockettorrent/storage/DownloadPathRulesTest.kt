package com.vap.pockettorrent.storage

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadPathRulesTest {

    private val filesDir = File("/data/user/0/com.vap.pockettorrent/files")
    private val external = File("/storage/emulated/0/Android/data/com.vap.pockettorrent/files/Download")
    private val packageName = "com.vap.pockettorrent"

    @Test
    fun `blank path uses external fallback on Android 11`() {
        val selection = DownloadPathRules.select(
            configuredPath = "",
            sdkInt = 30,
            packageName = packageName,
            externalFallback = external,
            filesDir = filesDir,
            usable = { true }
        )

        assertEquals(external, selection.directory)
        assertFalse(selection.usedConfiguredPath)
        assertFalse(selection.unsafeExplicitPath)
    }

    @Test
    fun `blank path uses internal Download on Android 17 even if external exists`() {
        val selection = DownloadPathRules.select(
            configuredPath = "   ",
            sdkInt = 37,
            packageName = packageName,
            externalFallback = external,
            filesDir = filesDir,
            usable = { true }
        )

        assertEquals(File(filesDir, "Download"), selection.directory)
        assertFalse(selection.usedConfiguredPath)
        assertFalse(selection.unsafeExplicitPath)
    }

    @Test
    fun `explicit app-specific external is preserved and flagged on Android 17`() {
        val configured = File(external, "custom")
        val selection = DownloadPathRules.select(
            configuredPath = configured.absolutePath,
            sdkInt = 37,
            packageName = packageName,
            externalFallback = external,
            filesDir = filesDir,
            usable = { true }
        )

        assertEquals(configured, selection.directory)
        assertTrue(selection.usedConfiguredPath)
        assertTrue(selection.unsafeExplicitPath)
    }

    @Test
    fun `explicit internal path is preserved and not flagged`() {
        val configured = File(filesDir, "custom")
        val selection = DownloadPathRules.select(
            configuredPath = configured.absolutePath,
            sdkInt = 37,
            packageName = packageName,
            externalFallback = external,
            filesDir = filesDir,
            usable = { true }
        )

        assertEquals(configured, selection.directory)
        assertTrue(selection.usedConfiguredPath)
        assertFalse(selection.unsafeExplicitPath)
    }

    @Test
    fun `relative or unusable configured path falls back`() {
        val relative = DownloadPathRules.select(
            configuredPath = "../Download",
            sdkInt = 37,
            packageName = packageName,
            externalFallback = external,
            filesDir = filesDir,
            usable = { true }
        )
        val unusable = DownloadPathRules.select(
            configuredPath = "/configured/Download",
            sdkInt = 37,
            packageName = packageName,
            externalFallback = external,
            filesDir = filesDir,
            usable = { false }
        )

        assertEquals(File(filesDir, "Download"), relative.directory)
        assertEquals(File(filesDir, "Download"), unusable.directory)
    }

    @Test
    fun `missing external fallback uses internal on any Android version`() {
        val selection = DownloadPathRules.select(
            configuredPath = "",
            sdkInt = 26,
            packageName = packageName,
            externalFallback = null,
            filesDir = filesDir,
            usable = { true }
        )

        assertEquals(File(filesDir, "Download"), selection.directory)
    }

    @Test
    fun `migration applies only to app-specific external on Android 17`() {
        val path = File(external, "custom").absolutePath

        assertTrue(DownloadPathRules.shouldMigrateExternalSavePath(path, 37, packageName))
        assertFalse(DownloadPathRules.shouldMigrateExternalSavePath(path, 30, packageName))
        assertFalse(
            DownloadPathRules.shouldMigrateExternalSavePath(
                "/storage/emulated/0/Download",
                37,
                packageName
            )
        )
        assertFalse(
            DownloadPathRules.shouldMigrateExternalSavePath(
                "/storage/emulated/0/Android/data/com.other.app/files/Download",
                37,
                packageName
            )
        )
    }
}
