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
        val restoredUserStopped = runBlocking {
            container.settingsRepository.userStopped.first()
        }
        TorrentForegroundService.restoreUserStopped(restoredUserStopped)
    }
}
