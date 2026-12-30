package com.vap.pockettorrent

import com.vap.pockettorrent.data.prefs.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/**
 * Применяет персистентные настройки к движку при старте процесса (P1-фикс).
 *
 * До этого `TorrentEngine.settings` инициализировался дефолтом `UserSettings()`
 * (например, `autoStopSeeding = true`), а `applyUserSettings` вызывался только
 * из экрана «Настройки». После force-stop/restart сохранённые в DataStore
 * значения не попадали в движок, и он принимал решения по дефолтам.
 *
 * Вызывается из [App.onCreate] до запуска сервиса, поэтому движок не успевает
 * принять решение по дефолтным настройкам. Нормализацию выполняет сам движок
 * в [com.vap.pockettorrent.p2p.TorrentEngineApi.applyUserSettings].
 */
class SettingsBootstrap(
    private val settings: Flow<UserSettings>,
    private val applyToEngine: (UserSettings) -> Unit,
) {
    suspend fun run() {
        applyToEngine(settings.first())
    }
}
