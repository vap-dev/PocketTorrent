package com.vap.pockettorrent.ui.add

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class AddSavePathRulesTest {

    private val fallback = File("/fallback/app-specific")

    @Test
    fun `blank configured path uses fallback`() {
        assertEquals(
            fallback,
            AddSavePathRules.resolve("", fallback) { true }
        )
        assertEquals(
            fallback,
            AddSavePathRules.resolve("   ", fallback) { true }
        )
    }

    @Test
    fun `absolute usable path wins over fallback`() {
        assertEquals(
            File("/configured/Download"),
            AddSavePathRules.resolve(
                "  /configured/Download  ",
                fallback
            ) { true }
        )
    }

    @Test
    fun `relative path ignores configured value`() {
        assertEquals(
            fallback,
            AddSavePathRules.resolve("../Download", fallback) { true }
        )
    }

    @Test
    fun `unusable absolute path falls back`() {
        assertEquals(
            fallback,
            AddSavePathRules.resolve("/configured/Download", fallback) { false }
        )
    }
}
