package com.vap.pockettorrent.ui.format

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class FormattersTest {

    private val ru = Locale.forLanguageTag("ru")
    private val en = Locale.forLanguageTag("en")

    @Test
    fun bytesUseLocaleSpecificUnitsAndDecimalSeparator() {
        val bytes = 5_800_000_000L
        assertEquals("5,4 ГБ", Formatters.formatBytes(bytes, ru))
        assertEquals("5.4 GB", Formatters.formatBytes(bytes, en))
        assertEquals("1023 Б", Formatters.formatBytes(1023L, ru))
        assertEquals("1023 B", Formatters.formatBytes(1023L, en))
        assertEquals("1 КБ", Formatters.formatBytes(1024L, ru))
        assertEquals("1 KB", Formatters.formatBytes(1024L, en))
        assertEquals("1,0 МБ", Formatters.formatBytes(1_048_576L, ru))
        assertEquals("1.0 MB", Formatters.formatBytes(1_048_576L, en))
    }

    @Test
    fun speedUsesLocaleSpecificUnits() {
        val speed = 14_800_000L
        assertEquals("14,1 МБ/с", Formatters.formatSpeed(speed, ru))
        assertEquals("14.1 MB/s", Formatters.formatSpeed(speed, en))
        assertEquals("512 КБ/с", Formatters.formatSpeed(512L * 1024L, ru))
        assertEquals("512 KB/s", Formatters.formatSpeed(512L * 1024L, en))
        assertEquals("128 Б/с", Formatters.formatSpeed(128L, ru))
        assertEquals("128 B/s", Formatters.formatSpeed(128L, en))
    }

    @Test
    fun percentSpacingMatchesLocaleConvention() {
        assertEquals("74 %", Formatters.formatPercent(0.74f, ru))
        assertEquals("74%", Formatters.formatPercent(0.74f, en))
        assertEquals("0 %", Formatters.formatPercent(-1f, ru))
        assertEquals("100%", Formatters.formatPercent(2f, en))
    }

    @Test
    fun etaUsesLocaleSpecificShortUnits() {
        assertEquals("1 мин 40 с", Formatters.formatEta(100L, ru))
        assertEquals("1m 40s", Formatters.formatEta(100L, en))
        assertEquals("2 ч 5 мин 3 с", Formatters.formatEta(2 * 3600L + 5 * 60L + 3L, ru))
        assertEquals("2h 5m 3s", Formatters.formatEta(2 * 3600L + 5 * 60L + 3L, en))
        assertEquals("—", Formatters.formatEta(-1L, ru))
        assertEquals("—", Formatters.formatEta(-1L, en))
    }

    @Test
    fun ratioUsesLocaleDecimalSeparator() {
        assertEquals("1,25", Formatters.formatRatio(1.25, ru))
        assertEquals("1.25", Formatters.formatRatio(1.25, en))
    }
}
