package com.vap.pockettorrent.p2p

import android.net.Uri
import com.vap.pockettorrent.data.prefs.UserSettings
import com.vap.pockettorrent.p2p.model.FilePriorityUi
import com.vap.pockettorrent.p2p.model.PauseReason
import com.vap.pockettorrent.p2p.model.PreviewState
import com.vap.pockettorrent.p2p.model.SessionStatsUi
import com.vap.pockettorrent.p2p.model.TorrentDetailUi
import com.vap.pockettorrent.p2p.model.TorrentStateUi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import java.io.File

interface TorrentEngineApi {
    val torrents: StateFlow<List<TorrentStateUi>>
    val totalStats: StateFlow<SessionStatsUi>
    val preview: StateFlow<PreviewState>

    fun start()
    suspend fun stopGracefully()

    fun addMagnet(
        magnetUri: String,
        saveDir: File,
        paused: Boolean = true
    )

    fun addTorrentFile(
        torrentBytes: ByteArray,
        saveDir: File,
        paused: Boolean = true
    )

    fun confirmPreview(
        infoHash: String,
        selectedFiles: Map<Int, FilePriorityUi>,
        saveDir: File
    )

    fun cancelPreview(infoHash: String)

    fun pauseTorrent(hash: String, reason: PauseReason)
    fun resumeTorrent(hash: String, expectedReason: PauseReason = PauseReason.USER)
    fun pauseActiveByPolicy(reason: PauseReason)
    fun resumePolicyPaused(reason: PauseReason)

    fun removeTorrent(hash: String, deleteFiles: Boolean)

    fun forceRecheck(hash: String)
    fun setFilePriority(hash: String, fileIndex: Int, priority: FilePriorityUi)
    fun addTracker(hash: String, url: String)

    fun observeDetail(hash: String): Flow<TorrentDetailUi>
    fun openFile(hash: String, fileIndex: Int): Uri

    fun applyUserSettings(settings: UserSettings)
}
