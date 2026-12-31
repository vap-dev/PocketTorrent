package com.vap.pockettorrent

import android.app.Application
import android.util.Log
import com.vap.pockettorrent.service.TorrentForegroundService
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class App : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        runBlocking {
            val userStopped = runCatching {
                container.settingsRepository.userStopped.first()
            }.onFailure {
                Log.w(TAG, "Не удалось прочитать user_stopped, используется false", it)
            }.getOrDefault(false)
            TorrentForegroundService.restoreUserStopped(userStopped)

            // Применяем персистентные настройки к движку до запуска сервиса,
            // чтобы он не стартовал с дефолтными UserSettings().
            runCatching {
                SettingsBootstrap(
                    settings = container.settingsRepository.settings,
                    applyToEngine = { container.torrentEngine.applyUserSettings(it) }
                ).run()
            }.onFailure {
                Log.w(TAG, "Не удалось применить настройки при старте", it)
            }
        }
    }

    private companion object {
        const val TAG = "PocketTorrent"
    }
}
