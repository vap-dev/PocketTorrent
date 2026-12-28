package com.vap.pockettorrent.ui.format

import java.util.Locale

object Formatters {

    fun formatBytes(bytes: Long, locale: Locale = Locale.getDefault()): String {
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        val tb = gb * 1024.0

        return when {
            bytes >= tb -> String.format(locale, "%.1f ТБ", bytes / tb)
            bytes >= gb -> String.format(locale, "%.1f ГБ", bytes / gb)
            bytes >= mb -> String.format(locale, "%.1f МБ", bytes / mb)
            bytes >= kb -> String.format(locale, "%.0f КБ", bytes / kb)
            else -> String.format(locale, "%d Б", bytes)
        }
    }

    fun formatSpeed(bytesPerSec: Long, locale: Locale = Locale.getDefault()): String {
        val kb = 1024.0
        val mb = kb * 1024.0
        return when {
            bytesPerSec >= mb -> String.format(locale, "%.1f МБ/с", bytesPerSec / mb)
            bytesPerSec >= kb -> String.format(locale, "%.0f КБ/с", bytesPerSec / kb)
            else -> String.format(locale, "%d Б/с", bytesPerSec)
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
