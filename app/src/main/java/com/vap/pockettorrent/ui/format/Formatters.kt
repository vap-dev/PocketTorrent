package com.vap.pockettorrent.ui.format

import java.util.Locale

object Formatters {

    private fun isRussian(locale: Locale): Boolean = locale.language == "ru"

    fun formatBytes(bytes: Long, locale: Locale = Locale.getDefault()): String {
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        val tb = gb * 1024.0
        val units = if (isRussian(locale)) {
            listOf("ТБ", "ГБ", "МБ", "КБ", "Б")
        } else {
            listOf("TB", "GB", "MB", "KB", "B")
        }

        return when {
            bytes >= tb -> String.format(locale, "%.1f %s", bytes / tb, units[0])
            bytes >= gb -> String.format(locale, "%.1f %s", bytes / gb, units[1])
            bytes >= mb -> String.format(locale, "%.1f %s", bytes / mb, units[2])
            bytes >= kb -> String.format(locale, "%.0f %s", bytes / kb, units[3])
            else -> String.format(locale, "%d %s", bytes, units[4])
        }
    }

    fun formatSpeed(bytesPerSec: Long, locale: Locale = Locale.getDefault()): String {
        val kb = 1024.0
        val mb = kb * 1024.0
        val units = if (isRussian(locale)) {
            listOf("МБ/с", "КБ/с", "Б/с")
        } else {
            listOf("MB/s", "KB/s", "B/s")
        }
        return when {
            bytesPerSec >= mb -> String.format(locale, "%.1f %s", bytesPerSec / mb, units[0])
            bytesPerSec >= kb -> String.format(locale, "%.0f %s", bytesPerSec / kb, units[1])
            else -> String.format(locale, "%d %s", bytesPerSec, units[2])
        }
    }

    fun formatPercent(progress: Float, locale: Locale = Locale.getDefault()): String {
        val percent = (progress.coerceIn(0f, 1f) * 100f).toInt()
        return if (locale.language == "ru") "$percent %" else "$percent%"
    }

    fun formatEta(seconds: Long, locale: Locale = Locale.getDefault()): String {
        if (seconds < 0) return "—"
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (locale.language == "ru") {
            buildString {
                if (h > 0) append("$h ч ")
                if (m > 0) append("$m мин ")
                if (s > 0 || (h == 0L && m == 0L)) append("$s с")
            }.trim()
        } else {
            buildString {
                if (h > 0) append("${h}h ")
                if (m > 0) append("${m}m ")
                if (s > 0 || (h == 0L && m == 0L)) append("${s}s")
            }.trim()
        }
    }

    fun formatRatio(ratio: Double, locale: Locale = Locale.getDefault()): String =
        String.format(locale, "%.2f", ratio)
}
