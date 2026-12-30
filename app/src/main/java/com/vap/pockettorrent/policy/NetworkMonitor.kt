package com.vap.pockettorrent.policy

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.vap.pockettorrent.data.prefs.SettingsRepository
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

interface NetworkMonitor {
    val isWifiOrEthernet: StateFlow<Boolean?>
    fun start()
    fun stop()
}

/**
 * CONTRACTS.md 9.1.
 *
 * Монитор сети сам читает UserSettings.wifiOnly и вызывает policy-методы
 * движка. При wifiOnly == false policy-методы не вызываются.
 */
class AndroidNetworkMonitor(
    context: Context,
    private val engine: TorrentEngineApi,
    private val settingsRepository: SettingsRepository
) : NetworkMonitor {

    private val appContext = context.applicationContext
    private val connectivityManager =
        appContext.getSystemService(ConnectivityManager::class.java)

    private val _isWifiOrEthernet = MutableStateFlow<Boolean?>(null)
    override val isWifiOrEthernet: StateFlow<Boolean?> = _isWifiOrEthernet.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var startJob: Job? = null
    private var callbackRegistered = false

    @Volatile
    private var started = false

    @Volatile
    private var wifiOnly = false

    @Volatile
    private var lastOnWifi: Boolean? = null

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities
        ) {
            updatePolicy(networkCapabilities, force = false)
        }

        override fun onLost(network: Network) {
            // Сеть могла быть потеряна, но activeNetwork уже указывает на новую.
            updatePolicy(currentCapabilities(), force = false)
        }
    }

    override fun start() {
        if (started) return
        started = true
        lastOnWifi = null

        startJob = scope.launch {
            wifiOnly = settingsRepository.settings.first().wifiOnly
            registerCallback()
            updatePolicy(currentCapabilities(), force = true)

            settingsRepository.settings.collect { settings ->
                val previous = wifiOnly
                wifiOnly = settings.wifiOnly
                if (previous != settings.wifiOnly) {
                    // Немедленный пересчёт: политика могла включиться/выключиться
                    // без изменения самой сети.
                    updatePolicy(currentCapabilities(), force = true)
                }
            }
        }
    }

    override fun stop() {
        if (!started) return
        started = false
        startJob?.cancel()
        startJob = null
        unregisterCallback()
    }

    private fun currentCapabilities(): NetworkCapabilities? =
        connectivityManager.getNetworkCapabilities(connectivityManager.activeNetwork)

    private fun registerCallback() {
        if (callbackRegistered) return
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        try {
            connectivityManager.registerNetworkCallback(
                request,
                callback,
                Handler(Looper.getMainLooper())
            )
            callbackRegistered = true
        } catch (t: Throwable) {
            Log.w(TAG, "Не удалось зарегистрировать NetworkCallback", t)
        }
    }

    private fun unregisterCallback() {
        if (!callbackRegistered) return
        try {
            connectivityManager.unregisterNetworkCallback(callback)
        } catch (t: Throwable) {
            Log.w(TAG, "Не удалось отменить регистрацию NetworkCallback", t)
        }
        callbackRegistered = false
    }

    private fun updatePolicy(capabilities: NetworkCapabilities?, force: Boolean) {
        val onWifi = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true ||
            capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true

        _isWifiOrEthernet.value = onWifi

        if (!force && lastOnWifi == onWifi) return
        lastOnWifi = onWifi

        when (NetworkPolicy.action(onWifi, wifiOnly)) {
            NetworkPolicyAction.PAUSE ->
                engine.pauseActiveByPolicy(PauseReason.WIFI_POLICY)

            NetworkPolicyAction.RESUME ->
                engine.resumePolicyPaused(PauseReason.WIFI_POLICY)

            NetworkPolicyAction.NONE -> Unit
        }
    }

    private companion object {
        const val TAG = "NetworkMonitor"
    }
}
