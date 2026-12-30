package com.vap.pockettorrent.policy

internal enum class BatteryPolicyAction {
    PAUSE,
    RESUME,
    NONE
}

/**
 * Чистая логика порога и гистерезиса BatteryMonitor (CONTRACTS.md 9.2).
 * Возобновление возможно только после threshold + 5%, поэтому в зоне
 * 20..24% при пороге 20% действие отсутствует.
 */
internal object BatteryPolicy {
    const val HYSTERESIS_PERCENT = 5

    fun action(
        percent: Int?,
        charging: Boolean?,
        threshold: Int,
        chargingOnly: Boolean
    ): BatteryPolicyAction {
        val shouldPause = (chargingOnly && charging == false) ||
            (percent != null && percent < threshold)

        val shouldResume = !shouldPause &&
            percent != null &&
            percent >= threshold + HYSTERESIS_PERCENT &&
            (!chargingOnly || charging == true)

        return when {
            shouldPause -> BatteryPolicyAction.PAUSE
            shouldResume -> BatteryPolicyAction.RESUME
            else -> BatteryPolicyAction.NONE
        }
    }
}
