package com.vap.pockettorrent.policy

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.vap.pockettorrent.data.prefs.SettingsRepository
import com.vap.pockettorrent.data.prefs.UserSettings
import com.vap.pockettorrent.p2p.TorrentEngineApi
import com.vap.pockettorrent.p2p.model.PauseReason
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

interface BatteryMonitor {
    val batteryPercent: StateFlow<Int?>
    val isCharging: StateFlow<Boolean?>
    fun start()
    fun stop()
}

/**
 * CONTRACTS.md 9.2.
 *
 * Порог и chargingOnly берутся из UserSettings. Гистерезис +5%.
 * Ручная пауза USER не снимается: resumePolicyPaused снимает только
 * BATTERY_POLICY.
 */
class AndroidBatteryMonitor(
    context: Context,
    private val engine: TorrentEngineApi,
    private val settingsRepository: SettingsRepository
) : BatteryMonitor {

    private val appContext = context.applicationContext
    private val batteryManager = appContext.getSystemService(BatteryManager::class.java)

    private val _batteryPercent = MutableStateFlow<Int?>(null)
    override val batteryPercent: StateFlow<Int?> = _batteryPercent.asStateFlow()

    private val _isCharging = MutableStateFlow<Boolean?>(null)
    override val isCharging: StateFlow<Boolean?> = _isCharging.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var startJob: Job? = null
    private var receiverRegistered = false
    private var stickyIntent: Intent? = null

    @Volatile
    private var started = false

    @Volatile
    private var threshold = UserSettings().batteryThreshold

    @Volatile
    private var chargingOnly = UserSettings().chargingOnly

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_BATTERY_CHANGED) {
                refresh(intent)
            }
        }
    }

    override fun start() {
        if (started) return
        started = true

        startJob = scope.launch {
            val settings = settingsRepository.settings.first()
            threshold = settings.batteryThreshold
            chargingOnly = settings.chargingOnly

            // Sticky-интент: начальное состояние до первого onReceive.
            stickyIntent = appContext.registerReceiver(
                null,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            )
            registerReceiver()
            refresh(stickyIntent)

            settingsRepository.settings.collect { current ->
                val changed = threshold != current.batteryThreshold ||
                    chargingOnly != current.chargingOnly
                threshold = current.batteryThreshold
                chargingOnly = current.chargingOnly
                if (changed) {
                    refresh(null)
                }
            }
        }
    }

    override fun stop() {
        if (!started) return
        started = false
        startJob?.cancel()
        startJob = null
        if (receiverRegistered) {
            try {
                appContext.unregisterReceiver(batteryReceiver)
            } catch (t: Throwable) {
                Log.w(TAG, "Не удалось отменить регистрацию BatteryReceiver", t)
            }
            receiverRegistered = false
        }
        stickyIntent = null
    }

    private fun registerReceiver() {
        if (receiverRegistered) return
        try {
            ContextCompat.registerReceiver(
                appContext,
                batteryReceiver,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            receiverRegistered = true
        } catch (t: Throwable) {
            Log.w(TAG, "Не удалось зарегистрировать BatteryReceiver", t)
        }
    }

    private fun refresh(intent: Intent?) {
        val charging = readCharging()
        val percent = readPercent(intent)

        _isCharging.value = charging
        _batteryPercent.value = percent

        applyPolicy(percent, charging)
    }

    private fun readCharging(): Boolean? =
        runCatching { batteryManager.isCharging }.getOrNull()

    private fun readPercent(intent: Intent?): Int? {
        val property = runCatching {
            batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        }.getOrNull()
        if (property != null && property in 0..100) return property

        // Fallback для устройств, где BATTERY_PROPERTY_CAPACITY недоступен.
        val source = intent ?: stickyIntent
        val level = source?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = source?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        if (level < 0 || scale <= 0) return null
        return (level * 100 / scale).coerceIn(0, 100)
    }

    private fun applyPolicy(percent: Int?, charging: Boolean?) {
        val shouldPause = (chargingOnly && charging == false) ||
            (percent != null && percent < threshold)

        val shouldResume = !shouldPause &&
            percent != null &&
            percent >= threshold + HYSTERESIS_PERCENT &&
            (!chargingOnly || charging == true)

        when {
            shouldPause -> engine.pauseActiveByPolicy(PauseReason.BATTERY_POLICY)
            shouldResume -> engine.resumePolicyPaused(PauseReason.BATTERY_POLICY)
        }
    }

    private companion object {
        const val TAG = "BatteryMonitor"
        const val HYSTERESIS_PERCENT = 5
    }
}
