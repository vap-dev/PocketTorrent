package com.vap.pockettorrent.ui.add

import java.io.File

/**
 * Выбор папки сохранения для предпросмотра.
 *
 * Настроенный путь используется только если он абсолютный и usable;
 * иначе возвращается app-specific fallback.
 */
internal object AddSavePathRules {
    fun resolve(
        configuredPath: String,
        fallback: File,
        usable: (File) -> Boolean
    ): File {
        val configured = configuredPath.trim()
        if (configured.isNotEmpty()) {
            val dir = File(configured)
            if (dir.isAbsolute && usable(dir)) return dir
        }
        return fallback
    }
}
