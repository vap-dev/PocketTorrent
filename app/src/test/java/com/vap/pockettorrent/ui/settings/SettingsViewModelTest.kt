package com.vap.pockettorrent.ui.settings

import com.vap.pockettorrent.data.prefs.UserSettings
import com.vap.pockettorrent.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `initial state reflects settings flow`() = runTest {
        val flow = MutableStateFlow(UserSettings(wifiOnly = false))
        val viewModel = SettingsViewModel(flow) { }

        assertEquals(false, viewModel.uiState.value.settings.wifiOnly)
        assertFalse(viewModel.uiState.value.isSaving)
    }

    @Test
    fun `update persists normalized settings and toggles saving`() = runTest {
        val flow = MutableStateFlow(UserSettings())
        val applied = mutableListOf<UserSettings>()
        val viewModel = SettingsViewModel(flow) { applied += it }

        viewModel.update { it.copy(batteryThreshold = 99, downloadLimitBytes = -5) }

        assertEquals(1, applied.size)
        assertEquals(50, applied[0].batteryThreshold)
        assertEquals(0L, applied[0].downloadLimitBytes)
        assertFalse(viewModel.uiState.value.isSaving)
    }

    @Test
    fun `battery threshold is clamped to 5 through 50`() = runTest {
        val flow = MutableStateFlow(UserSettings())
        val applied = mutableListOf<UserSettings>()
        val viewModel = SettingsViewModel(flow) { applied += it }

        viewModel.update { it.copy(batteryThreshold = 0) }
        assertEquals(5, applied[0].batteryThreshold)

        viewModel.update { it.copy(batteryThreshold = 51) }
        assertEquals(50, applied[1].batteryThreshold)
    }

    @Test
    fun `negative speed limits are clamped to zero`() = runTest {
        val flow = MutableStateFlow(UserSettings())
        val applied = mutableListOf<UserSettings>()
        val viewModel = SettingsViewModel(flow) { applied += it }

        viewModel.update {
            it.copy(downloadLimitBytes = -1024, uploadLimitBytes = -1)
        }
        assertEquals(0L, applied[0].downloadLimitBytes)
        assertEquals(0L, applied[0].uploadLimitBytes)
    }

    @Test
    fun `flow emission updates state after save`() = runTest {
        val flow = MutableStateFlow(UserSettings())
        val viewModel = SettingsViewModel(flow) { new ->
            flow.value = new
        }

        viewModel.update { it.copy(wifiOnly = false) }

        assertEquals(false, viewModel.uiState.value.settings.wifiOnly)
    }

    @Test
    fun `positive values are kept unchanged`() = runTest {
        val flow = MutableStateFlow(UserSettings())
        val applied = mutableListOf<UserSettings>()
        val viewModel = SettingsViewModel(flow) { applied += it }

        viewModel.update {
            it.copy(
                batteryThreshold = 30,
                ratioLimit = 2.5,
                downloadLimitBytes = 2048,
                uploadLimitBytes = 1024
            )
        }
        assertEquals(30, applied[0].batteryThreshold)
        assertEquals(2.5, applied[0].ratioLimit, 0.0)
        assertEquals(2048L, applied[0].downloadLimitBytes)
        assertEquals(1024L, applied[0].uploadLimitBytes)
    }
}
