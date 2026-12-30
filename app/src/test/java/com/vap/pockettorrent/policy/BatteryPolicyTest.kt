package com.vap.pockettorrent.policy

import org.junit.Assert.assertEquals
import org.junit.Test

class BatteryPolicyTest {

    @Test
    fun `below threshold pauses`() {
        assertEquals(
            BatteryPolicyAction.PAUSE,
            BatteryPolicy.action(percent = 19, charging = false, threshold = 20, chargingOnly = false)
        )
    }

    @Test
    fun `hysteresis band does not resume or pause`() {
        assertEquals(
            BatteryPolicyAction.NONE,
            BatteryPolicy.action(percent = 20, charging = false, threshold = 20, chargingOnly = false)
        )
        assertEquals(
            BatteryPolicyAction.NONE,
            BatteryPolicy.action(percent = 24, charging = false, threshold = 20, chargingOnly = false)
        )
    }

    @Test
    fun `threshold plus hysteresis resumes`() {
        assertEquals(
            BatteryPolicyAction.RESUME,
            BatteryPolicy.action(percent = 25, charging = false, threshold = 20, chargingOnly = false)
        )
    }

    @Test
    fun `charging only pauses when charger is disconnected`() {
        assertEquals(
            BatteryPolicyAction.PAUSE,
            BatteryPolicy.action(percent = 100, charging = false, threshold = 20, chargingOnly = true)
        )
    }

    @Test
    fun `charging only resumes when charger is connected and threshold is passed`() {
        assertEquals(
            BatteryPolicyAction.RESUME,
            BatteryPolicy.action(percent = 100, charging = true, threshold = 20, chargingOnly = true)
        )
    }

    @Test
    fun `disconnected charger without chargingOnly is eligible to resume`() {
        assertEquals(
            BatteryPolicyAction.RESUME,
            BatteryPolicy.action(percent = 30, charging = false, threshold = 20, chargingOnly = false)
        )
    }

    @Test
    fun `hysteresis applies to custom threshold`() {
        assertEquals(
            BatteryPolicyAction.NONE,
            BatteryPolicy.action(percent = 54, charging = true, threshold = 50, chargingOnly = true)
        )
        assertEquals(
            BatteryPolicyAction.RESUME,
            BatteryPolicy.action(percent = 55, charging = true, threshold = 50, chargingOnly = true)
        )
    }

    @Test
    fun `charging only supports unknown percent`() {
        assertEquals(
            BatteryPolicyAction.PAUSE,
            BatteryPolicy.action(percent = null, charging = false, threshold = 20, chargingOnly = true)
        )
        assertEquals(
            BatteryPolicyAction.NONE,
            BatteryPolicy.action(percent = null, charging = true, threshold = 20, chargingOnly = true)
        )
    }
}
