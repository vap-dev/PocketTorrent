package com.vap.pockettorrent.data.prefs

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SettingsRepositoryCorruptionTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `corrupt preferences reset to defaults and keep diagnostic copy`() = runBlocking {
        val file = File(tempFolder.root, "pockettorrent_settings.preferences_pb")
        val invalid = "not-a-valid-protobuf".toByteArray()
        file.writeBytes(invalid)

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val repository = SettingsRepository(SettingsDataStore.create(file, scope))

            assertEquals(UserSettings(), repository.settings.first())
            assertFalse(repository.userStopped.first())

            val backup = file.parentFile?.listFiles()?.singleOrNull {
                it.name.startsWith("${file.name}.corrupt-")
            }
            assertNotNull("Повреждённый файл должен сохраняться для диагностики", backup)
            assertArrayEquals(invalid, backup!!.readBytes())
        } finally {
            scope.cancel()
        }
    }
}
