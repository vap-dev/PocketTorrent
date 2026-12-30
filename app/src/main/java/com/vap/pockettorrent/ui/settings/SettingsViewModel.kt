package com.vap.pockettorrent.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.vap.pockettorrent.App
import com.vap.pockettorrent.data.prefs.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** CONTRACTS.md 13.4. */
data class SettingsUiState(
    val settings: UserSettings = UserSettings(),
    val isSaving: Boolean = false
)

/**
 * Экран «Настройки» (SPEC.md 2.3, CONTRACTS.md 13.4).
 *
 * Зависимости переданы явно, чтобы состояние экрана проверялось unit-тестами
 * без Android-контекста (как DetailViewModel):
 * - [settingsFlow] — источник истины из DataStore;
 * - [onApply] — сохранение в DataStore + вызов `engine.applyUserSettings`.
 *
 * Все изменения нормализуются ([UserSettings.normalized]): порог батареи
 * 5..50, лимиты скорости и ratio ≥ 0.
 */
class SettingsViewModel(
    private val settingsFlow: Flow<UserSettings>,
    private val onApply: suspend (UserSettings) -> Unit,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            settingsFlow.collect { settings ->
                _uiState.update { it.copy(settings = settings) }
            }
        }
    }

    /**
     * Применяет [transform] к текущим настройкам, нормализует результат,
     * сохраняет в DataStore и передаёт движку через [onApply].
     */
    fun update(transform: (UserSettings) -> UserSettings) {
        val updated = transform(_uiState.value.settings).normalized()
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            try {
                onApply(updated)
            } finally {
                _uiState.update { it.copy(isSaving = false) }
            }
        }
    }

    companion object {
        fun factory(): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[
                    ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY
                ] as App
                SettingsViewModel(
                    settingsFlow = app.container.settingsRepository.settings,
                    onApply = { settings ->
                        app.container.settingsRepository.update { settings }
                        app.container.torrentEngine.applyUserSettings(settings)
                    }
                )
            }
        }
    }
}
