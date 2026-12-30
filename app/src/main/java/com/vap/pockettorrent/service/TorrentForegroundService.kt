package com.vap.pockettorrent.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.vap.pockettorrent.App
import com.vap.pockettorrent.AppContainer
import com.vap.pockettorrent.MainActivity
import com.vap.pockettorrent.R
import com.vap.pockettorrent.p2p.TorrentEngineApi
import com.vap.pockettorrent.p2p.model.PauseReason
import com.vap.pockettorrent.p2p.model.SessionStatsUi
import com.vap.pockettorrent.p2p.model.TorrentStateUi
import com.vap.pockettorrent.p2p.model.TorrentUiStatus
import com.vap.pockettorrent.policy.AndroidBatteryMonitor
import com.vap.pockettorrent.policy.AndroidNetworkMonitor
import com.vap.pockettorrent.policy.BatteryMonitor
import com.vap.pockettorrent.policy.NetworkMonitor
import com.vap.pockettorrent.ui.format.Formatters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean

object ServiceContract {
    const val CHANNEL_ID = "torrent_download_channel"
    const val NOTIFICATION_ID = 1001

    const val ACTION_PAUSE_ALL = "com.vap.pockettorrent.PAUSE_ALL"
    const val ACTION_RESUME_ALL = "com.vap.pockettorrent.RESUME_ALL"
    const val ACTION_STOP = "com.vap.pockettorrent.STOP"
}

/**
 * CONTRACTS.md 8, SPEC.md 3.3–3.4.
 *
 * Сервис не создаёт движок: берёт singleton из AppContainer.
 */
class TorrentForegroundService : Service() {

    private val container: AppContainer
        get() = (application as App).container

    private val engine: TorrentEngineApi
        get() = container.torrentEngine

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val finalSyncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var observeJob: Job? = null
    private var syncJob: Job? = null
    private var networkMonitor: NetworkMonitor? = null
    private var batteryMonitor: BatteryMonitor? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private val syncMutex = Mutex()
    private var lastSyncedSnapshot: List<TorrentSyncKey>? = null

    private val stopping = AtomicBoolean(false)
    private var lastNotificationUpdateMs = 0L
    private var lastActionWasPause: Boolean? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true

        createNotificationChannel()
        ServiceCompat.startForeground(
            this,
            ServiceContract.NOTIFICATION_ID,
            buildNotification(stats = null, torrents = null),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        )

        if (userStopped) {
            requestStop(stopEngine = false)
            return
        }

        engine.start()
        startMonitors()
        observeEngine()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ServiceContract.ACTION_PAUSE_ALL ->
                engine.pauseActiveByPolicy(PauseReason.USER)

            ServiceContract.ACTION_RESUME_ALL ->
                engine.resumePolicyPaused(PauseReason.USER)

            ServiceContract.ACTION_STOP -> {
                userStopped = true
                requestStop(stopEngine = true, persistUserStopped = true)
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent): IBinder? = null

    override fun onDestroy() {
        isRunning = false
        observeJob?.cancel()
        observeJob = null
        syncJob?.cancel()
        syncJob = null

        // Страховка для путей, где сервис уничтожается без requestStop().
        // При userStopped движок мог вообще не стартовать — не создаём его
        // только ради финальной синхронизации.
        if (!userStopped) {
            finalSyncScope.launch {
                try {
                    syncLatestIfNeeded()
                } finally {
                    finalSyncScope.cancel()
                }
            }
        }

        stopMonitors()
        releaseWakeLock()

        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startMonitors() {
        networkMonitor = AndroidNetworkMonitor(
            context = applicationContext,
            engine = engine,
            settingsRepository = container.settingsRepository
        ).also { it.start() }

        batteryMonitor = AndroidBatteryMonitor(
            context = applicationContext,
            engine = engine,
            settingsRepository = container.settingsRepository
        ).also { it.start() }
    }

    private fun stopMonitors() {
        networkMonitor?.stop()
        networkMonitor = null
        batteryMonitor?.stop()
        batteryMonitor = null
    }

    @OptIn(FlowPreview::class)
    private fun observeEngine() {
        observeJob = serviceScope.launch {
            combine(engine.torrents, engine.totalStats) { torrents, stats ->
                torrents to stats
            }.collect { (torrents, stats) ->
                onEngineState(torrents, stats)
            }
        }

        syncJob = serviceScope.launch {
            engine.torrents
                .map { torrents -> SyncBatch(snapshotOf(torrents), torrents) }
                .distinctUntilChanged { old, new -> old.snapshot == new.snapshot }
                .debounce(SYNC_DEBOUNCE_MS)
                .collect { batch -> syncTorrents(batch) }
        }
    }

    private fun snapshotOf(torrents: List<TorrentStateUi>): List<TorrentSyncKey> =
        torrents.map { state ->
            TorrentSyncKey(
                infoHash = state.infoHash,
                status = state.status,
                pauseReason = state.pauseReason,
                progressBucket = (state.progress.coerceIn(0f, 1f) * 1_000).toInt()
            )
        }.sortedBy { it.infoHash }

    private suspend fun syncTorrents(batch: SyncBatch) {
        syncMutex.withLock {
            if (batch.snapshot == lastSyncedSnapshot) return

            try {
                container.torrentRepository.syncFromEngine(batch.torrents)
                lastSyncedSnapshot = batch.snapshot
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                Log.w(TAG, "Не удалось синхронизировать торренты с Room", t)
            }
        }
    }

    private suspend fun syncLatestIfNeeded() {
        withTimeoutOrNull(SYNC_FINAL_TIMEOUT_MS) {
            val torrents = engine.torrents.value
            syncTorrents(SyncBatch(snapshotOf(torrents), torrents))
        }
    }

    private fun onEngineState(
        torrents: List<TorrentStateUi>,
        stats: SessionStatsUi
    ) {
        val hasActive = torrents.any { it.status in ACTIVE_STATUSES }

        updateWakeLock(hasActive)
        updateNotificationIfNeeded(torrents, stats, hasActive)

        if (shouldStopService(torrents)) {
            // SPEC.md 3.3: сервис останавливается, но движок остаётся
            // запущенным, чтобы пользователь мог возобновить задачи.
            requestStop(stopEngine = false)
        }
    }

    private fun shouldStopService(torrents: List<TorrentStateUi>): Boolean {
        val hasActive = torrents.any { it.status in ACTIVE_STATUSES }
        val hasPolicyPaused = torrents.any {
            it.pauseReason == PauseReason.WIFI_POLICY ||
                it.pauseReason == PauseReason.BATTERY_POLICY
        }
        val allUserPausedOrDone = torrents.all {
            (it.status == TorrentUiStatus.PAUSED &&
                it.pauseReason == PauseReason.USER) ||
                it.status == TorrentUiStatus.COMPLETED
        }

        return !hasActive && !hasPolicyPaused && allUserPausedOrDone
    }

    private fun updateNotificationIfNeeded(
        torrents: List<TorrentStateUi>,
        stats: SessionStatsUi,
        hasActive: Boolean
    ) {
        val now = SystemClock.elapsedRealtime()
        val actionChanged = lastActionWasPause != hasActive

        // Троттлинг: не чаще раза в секунду, но смена действия обновляет сразу.
        if (!actionChanged &&
            now - lastNotificationUpdateMs < NOTIFICATION_UPDATE_INTERVAL_MS
        ) {
            return
        }

        lastNotificationUpdateMs = now
        lastActionWasPause = hasActive

        if (!canPostNotifications()) return

        NotificationManagerCompat.from(this).notify(
            ServiceContract.NOTIFICATION_ID,
            buildNotification(stats, torrents)
        )
    }

    private fun canPostNotifications(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun buildNotification(
        stats: SessionStatsUi?,
        torrents: List<TorrentStateUi>?
    ): Notification {
        val hasActive = torrents?.any { it.status in ACTIVE_STATUSES } ?: false
        val showPause = torrents == null || hasActive

        val text = when {
            stats == null || torrents == null ->
                getString(R.string.notification_starting)

            hasActive -> getString(
                R.string.notification_stats,
                Formatters.formatSpeed(stats.downloadRate),
                Formatters.formatSpeed(stats.uploadRate),
                stats.activeCount
            )

            else -> getString(R.string.notification_waiting)
        }

        val toggleAction = if (showPause) {
            ServiceContract.ACTION_PAUSE_ALL
        } else {
            ServiceContract.ACTION_RESUME_ALL
        }
        val toggleIcon = if (showPause) {
            android.R.drawable.ic_media_pause
        } else {
            android.R.drawable.ic_media_play
        }
        val toggleTitle = getString(
            if (showPause) R.string.action_pause else R.string.action_resume
        )
        val toggleRequestCode = if (showPause) REQUEST_PAUSE else REQUEST_RESUME

        return NotificationCompat.Builder(this, ServiceContract.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(contentPendingIntent())
            .addAction(
                toggleIcon,
                toggleTitle,
                actionPendingIntent(toggleAction, toggleRequestCode)
            )
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                getString(R.string.action_stop),
                actionPendingIntent(ServiceContract.ACTION_STOP, REQUEST_STOP)
            )
            .build()
    }

    private fun contentPendingIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            this,
            REQUEST_OPEN,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun actionPendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, TorrentForegroundService::class.java).setAction(action)
        // Сервис уже foreground, но getForegroundService гарантирует, что
        // системные ограничения фонового старта не отбросят действие из шторки.
        return PendingIntent.getForegroundService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            ServiceContract.CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_description)
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(channel)
    }

    private fun updateWakeLock(hasActive: Boolean) {
        if (hasActive) {
            acquireWakeLock()
        } else {
            releaseWakeLock()
        }
    }

    private fun acquireWakeLock() {
        val lock = wakeLock ?: runCatching {
            getSystemService(PowerManager::class.java)
                .newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK,
                    "$packageName:TorrentForegroundService"
                )
                .apply { setReferenceCounted(false) }
        }.getOrNull()?.also { wakeLock = it } ?: return

        if (!lock.isHeld) {
            runCatching { lock.acquire() }
                .onFailure { Log.w(TAG, "Не удалось взять WakeLock", it) }
        }
    }

    private fun releaseWakeLock() {
        val lock = wakeLock ?: return
        if (lock.isHeld) {
            runCatching { lock.release() }
                .onFailure { Log.w(TAG, "Не удалось освободить WakeLock", it) }
        }
    }

    private fun requestStop(stopEngine: Boolean, persistUserStopped: Boolean = false) {
        if (!stopping.compareAndSet(false, true)) return

        observeJob?.cancel()
        observeJob = null
        syncJob?.cancel()
        syncJob = null
        stopMonitors()
        releaseWakeLock()

        serviceScope.launch {
            try {
                if (persistUserStopped) {
                    try {
                        container.settingsRepository.setUserStopped(true)
                    } catch (t: Throwable) {
                        Log.w(TAG, "Не удалось сохранить флаг «Выход»", t)
                    }
                }
                if (stopEngine) {
                    engine.stopGracefully()
                }
            } catch (t: Throwable) {
                Log.w(TAG, "stopGracefully завершился с ошибкой", t)
            } finally {
                // Если сервис поднят при уже установленном userStopped, движок
                // не стартовал: обращение к engine.torrents создало бы его.
                if (!userStopped || persistUserStopped) {
                    try {
                        syncLatestIfNeeded()
                    } catch (t: Throwable) {
                        Log.w(TAG, "Финальная синхронизация с Room не удалась", t)
                    }
                }
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    companion object {
        @Volatile
        var isRunning: Boolean = false
            private set

        @Volatile
        var userStopped: Boolean = false
            private set

        /** Явное resume/add снимает запрет автозапуска после «Выхода». */
        fun clearUserStopped() {
            userStopped = false
        }

        /** Восстановление сохранённого флага при старте процесса. */
        fun restoreUserStopped(value: Boolean) {
            userStopped = value
        }

        const val TAG = "TorrentFgService"
        const val NOTIFICATION_UPDATE_INTERVAL_MS = 1_000L
        const val SYNC_DEBOUNCE_MS = 500L
        const val SYNC_FINAL_TIMEOUT_MS = 1_000L

        const val REQUEST_OPEN = 0
        const val REQUEST_PAUSE = 1
        const val REQUEST_RESUME = 2
        const val REQUEST_STOP = 3

        val ACTIVE_STATUSES = setOf(
            TorrentUiStatus.DOWNLOADING,
            TorrentUiStatus.CHECKING,
            TorrentUiStatus.SEEDING
        )
    }
}

private data class TorrentSyncKey(
    val infoHash: String,
    val status: TorrentUiStatus,
    val pauseReason: PauseReason?,
    val progressBucket: Int
)

private data class SyncBatch(
    val snapshot: List<TorrentSyncKey>,
    val torrents: List<TorrentStateUi>
)
