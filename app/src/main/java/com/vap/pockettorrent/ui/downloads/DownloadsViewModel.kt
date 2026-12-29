package com.vap.pockettorrent.ui.downloads

import android.app.Application
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vap.pockettorrent.App
import com.vap.pockettorrent.data.db.TorrentEntity
import com.vap.pockettorrent.p2p.model.PauseReason
import com.vap.pockettorrent.p2p.model.SessionStatsUi
import com.vap.pockettorrent.p2p.model.TorrentStateUi
import com.vap.pockettorrent.p2p.model.TorrentUiStatus
import com.vap.pockettorrent.service.TorrentForegroundService
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DownloadsUiState(
    val filter: DownloadsFilter = DownloadsFilter.ALL,
    val torrents: List<TorrentStateUi> = emptyList(),
    val stats: SessionStatsUi = SessionStatsUi(),
    val networkLabel: String = "—",
    val isLoading: Boolean = false
)

enum class DownloadsFilter { ALL, DOWNLOADING, COMPLETED }

sealed interface DownloadsEvent {
    data class SetFilter(val filter: DownloadsFilter) : DownloadsEvent
    data class Pause(val hash: String) : DownloadsEvent
    data class Resume(val hash: String) : DownloadsEvent
    data class Delete(val hash: String, val deleteFiles: Boolean) : DownloadsEvent
    data class Recheck(val hash: String) : DownloadsEvent
}

/**
 * CONTRACTS.md 13.1.
 *
 * Состав списка хранится в Room, live-значения (статус, прогресс, скорости)
 * подмешиваются из engine.torrents по infoHash. Engine-состояния
 * синхронизируются в Room, чтобы список переживал пересоздание UI.
 */
class DownloadsViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as App).container
    private val engine = container.torrentEngine
    private val repository = container.torrentRepository

    private val filter = MutableStateFlow(DownloadsFilter.ALL)
    private val networkLabel = MutableStateFlow("—")
    private val initialSyncDone = MutableStateFlow(false)

    private val pendingDeletes = mutableSetOf<String>()
    private val syncedEntities = mutableMapOf<String, TorrentEntity>()

    private data class TorrentSources(
        val entities: List<TorrentEntity>,
        val engineStates: List<TorrentStateUi>
    )

    private val torrentSources = combine(
        repository.observeAll(),
        engine.torrents
    ) { entities, states ->
        TorrentSources(entities, states)
    }

    val uiState: StateFlow<DownloadsUiState> = combine(
        torrentSources,
        engine.totalStats,
        filter,
        networkLabel,
        initialSyncDone
    ) { sources, stats, activeFilter, label, synced ->
        val liveByHash = sources.engineStates.associateBy { it.infoHash }
        val merged = sources.entities.map { entity ->
            liveByHash[entity.infoHash] ?: entity.toFallbackState()
        }
        DownloadsUiState(
            filter = activeFilter,
            torrents = filterTorrents(merged, activeFilter),
            stats = stats,
            networkLabel = label,
            isLoading = !synced
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DownloadsUiState(isLoading = true)
    )

    init {
        if (!TorrentForegroundService.userStopped) {
            engine.start()
        }
        viewModelScope.launch { observeEngineStates() }
        viewModelScope.launch { observeNetworkLabel() }
    }

    fun onEvent(event: DownloadsEvent) {
        when (event) {
            is DownloadsEvent.SetFilter -> filter.value = event.filter

            is DownloadsEvent.Pause ->
                engine.pauseTorrent(event.hash, PauseReason.USER)

            is DownloadsEvent.Resume -> {
                TorrentForegroundService.clearUserStopped()
                engine.start()
                engine.resumeTorrent(event.hash)
            }

            is DownloadsEvent.Delete ->
                deleteTorrent(event.hash, event.deleteFiles)

            is DownloadsEvent.Recheck ->
                engine.forceRecheck(event.hash)
        }
    }

    private suspend fun observeEngineStates() {
        engine.torrents.collect { states ->
            try {
                syncRoom(states)
            } catch (t: Throwable) {
                Log.w(TAG, "Не удалось синхронизировать торренты с Room", t)
            }
            initialSyncDone.value = true
            updateForegroundService(states)
        }
    }

    private suspend fun syncRoom(states: List<TorrentStateUi>) {
        val hashes = states.mapTo(HashSet()) { it.infoHash }
        pendingDeletes.retainAll(hashes)

        states.forEach { state ->
            if (state.infoHash in pendingDeletes) return@forEach
            val entity = state.toEntity()
            if (syncedEntities[state.infoHash] != entity) {
                repository.upsert(entity)
                syncedEntities[state.infoHash] = entity
            }
        }
    }

    private fun deleteTorrent(hash: String, deleteFiles: Boolean) {
        pendingDeletes += hash
        syncedEntities.remove(hash)
        engine.removeTorrent(hash, deleteFiles)
        viewModelScope.launch {
            try {
                repository.delete(hash)
            } catch (t: Throwable) {
                Log.w(TAG, "Не удалось удалить торрент из Room: $hash", t)
            }
        }
    }

    private fun updateForegroundService(states: List<TorrentStateUi>) {
        val hasActive = states.any { it.status in ACTIVE_STATUSES }
        val hasPolicyPaused = states.any {
            it.pauseReason == PauseReason.WIFI_POLICY ||
                it.pauseReason == PauseReason.BATTERY_POLICY
        }
        val allUserPausedOrDone = states.all {
            (it.status == TorrentUiStatus.PAUSED &&
                it.pauseReason == PauseReason.USER) ||
                it.status == TorrentUiStatus.COMPLETED
        }
        val shouldStop = !hasActive && !hasPolicyPaused && allUserPausedOrDone

        val app = getApplication<App>()
        when {
            hasActive -> {
                if (!TorrentForegroundService.isRunning &&
                    !TorrentForegroundService.userStopped
                ) {
                    ContextCompat.startForegroundService(
                        app,
                        Intent(app, TorrentForegroundService::class.java)
                    )
                }
            }

            shouldStop && TorrentForegroundService.isRunning -> {
                app.stopService(Intent(app, TorrentForegroundService::class.java))
            }
        }
    }

    private fun observeNetworkLabel() {
        viewModelScope.launch {
            networkLabelFlow().collect { networkLabel.value = it }
        }
    }

    private fun networkLabelFlow(): Flow<String> = callbackFlow {
        val app = getApplication<App>()
        val connectivityManager =
            app.getSystemService(ConnectivityManager::class.java)

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(connectivityManager.networkLabel())
            }

            override fun onLost(network: Network) {
                trySend(connectivityManager.networkLabel())
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) {
                trySend(connectivityManager.networkLabel())
            }
        }

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching {
            connectivityManager.registerNetworkCallback(request, callback)
        }

        trySend(connectivityManager.networkLabel())
        awaitClose {
            runCatching {
                connectivityManager.unregisterNetworkCallback(callback)
            }
        }
    }

    private fun ConnectivityManager.networkLabel(): String {
        val capabilities = getNetworkCapabilities(activeNetwork) ?: return "Нет сети"
        return when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ->
                "Wi-Fi"

            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ->
                "Моб. сеть"

            else -> "Нет сети"
        }
    }

    private fun TorrentStateUi.toEntity(): TorrentEntity = TorrentEntity(
        infoHash = infoHash,
        name = name,
        savePath = savePath,
        totalBytes = totalBytes,
        addedAt = addedAt,
        completedAt = completedAt,
        lastStatus = status.name,
        pauseReason = pauseReason?.name
    )

    private fun TorrentEntity.toFallbackState(): TorrentStateUi {
        val status = runCatching { TorrentUiStatus.valueOf(lastStatus) }
            .getOrDefault(TorrentUiStatus.PAUSED)
        val reason = pauseReason?.let {
            runCatching { PauseReason.valueOf(it) }.getOrNull()
        }
        return TorrentStateUi(
            infoHash = infoHash,
            name = name,
            status = status,
            pauseReason = reason,
            progress = 0f,
            downloadedBytes = 0L,
            totalBytes = totalBytes,
            downloadRate = 0L,
            uploadRate = 0L,
            etaSeconds = -1L,
            peers = 0,
            seeds = 0,
            ratio = 0.0,
            savePath = savePath,
            addedAt = addedAt,
            completedAt = completedAt
        )
    }

    private companion object {
        const val TAG = "DownloadsViewModel"

        val ACTIVE_STATUSES = setOf(
            TorrentUiStatus.DOWNLOADING,
            TorrentUiStatus.CHECKING,
            TorrentUiStatus.SEEDING
        )
    }
}

internal fun filterTorrents(
    torrents: List<TorrentStateUi>,
    filter: DownloadsFilter
): List<TorrentStateUi> = when (filter) {
    DownloadsFilter.ALL -> torrents

    DownloadsFilter.DOWNLOADING -> torrents.filter {
        it.status == TorrentUiStatus.DOWNLOADING ||
            it.status == TorrentUiStatus.CHECKING ||
            it.status == TorrentUiStatus.SEEDING
    }

    DownloadsFilter.COMPLETED -> torrents.filter {
        it.status == TorrentUiStatus.COMPLETED ||
            (it.status == TorrentUiStatus.PAUSED &&
                it.pauseReason == PauseReason.SEEDING_STOP)
    }
}
