package com.vap.pockettorrent.policy

import org.junit.Assert.assertEquals
import org.junit.Test

class NetworkPolicyTest {

    @Test
    fun `wifiOnly disabled never acts`() {
        assertEquals(
            NetworkPolicyAction.NONE,
            NetworkPolicy.action(onWifi = false, wifiOnly = false)
        )
        assertEquals(
            NetworkPolicyAction.NONE,
            NetworkPolicy.action(onWifi = true, wifiOnly = false)
        )
    }

    @Test
    fun `wifi return resumes policy pause`() {
        assertEquals(
            NetworkPolicyAction.RESUME,
            NetworkPolicy.action(onWifi = true, wifiOnly = true)
        )
    }

    @Test
    fun `cellular or no network pauses`() {
        assertEquals(
            NetworkPolicyAction.PAUSE,
            NetworkPolicy.action(onWifi = false, wifiOnly = true)
        )
    }
}
