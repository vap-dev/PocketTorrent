package com.vap.pockettorrent

import android.content.Context
import com.vap.pockettorrent.data.TorrentRepository
import com.vap.pockettorrent.data.db.AppDatabase
import com.vap.pockettorrent.data.prefs.SettingsRepository
import com.vap.pockettorrent.p2p.FakeTorrentEngine
import com.vap.pockettorrent.p2p.TorrentDisplayMetadata
import com.vap.pockettorrent.p2p.TorrentEngine
import com.vap.pockettorrent.p2p.TorrentEngineApi

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(appContext)
    }

    /** Singleton на время жизни процесса (CONTRACTS.md 10.2). */
    val torrentRepository: TorrentRepository by lazy {
        TorrentRepository(AppDatabase.create(appContext).torrentDao())
    }

    val torrentEngine: TorrentEngineApi by lazy {
        if (BuildConfig.FAKE_ENGINE) {
            FakeTorrentEngine()
        } else {
            TorrentEngine(
                context = appContext,
                metadataFallback = { hash ->
                    torrentRepository.find(hash)?.let { entity ->
                        TorrentDisplayMetadata(
                            name = entity.name,
                            totalBytes = entity.totalBytes
                        )
                    }
                },
                savePathFallback = { hash ->
                    torrentRepository.find(hash)?.savePath
                },
                onSavePathMigrated = { hash, savePath ->
                    torrentRepository.updateSavePath(hash, savePath)
                }
            )
        }
    }
}
