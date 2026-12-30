package com.vap.pockettorrent.policy

internal enum class NetworkPolicyAction {
    PAUSE,
    RESUME,
    NONE
}

/**
 * Чистое правило решения NetworkMonitor (CONTRACTS.md 9.1), вынесенное из
 * [AndroidNetworkMonitor] для проверки JVM-тестами.
 *
 * При wifiOnly == false политика не вмешивается (NONE). Иначе: сеть
 * Wi-Fi/Ethernet → RESUME, любая другая (или отсутствие сети) → PAUSE.
 */
internal object NetworkPolicy {

    fun action(onWifi: Boolean, wifiOnly: Boolean): NetworkPolicyAction = when {
        !wifiOnly -> NetworkPolicyAction.NONE
        onWifi -> NetworkPolicyAction.RESUME
        else -> NetworkPolicyAction.PAUSE
    }
}
