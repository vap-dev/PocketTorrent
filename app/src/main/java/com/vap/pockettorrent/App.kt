package com.vap.pockettorrent

import android.app.Application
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
            TorrentForegroundService.restoreUserStopped(
                container.settingsRepository.userStopped.first()
            )
            // Применяем персистентные настройки к движку до запуска сервиса,
            // чтобы он не стартовал с дефолтными UserSettings().
            SettingsBootstrap(
                settings = container.settingsRepository.settings,
                applyToEngine = { container.torrentEngine.applyUserSettings(it) }
            ).run()
        }
    }
}
