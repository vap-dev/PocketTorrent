package com.vap.pockettorrent.storage

import java.io.File

internal data class DownloadPathSelection(
    val directory: File,
    val usedConfiguredPath: Boolean,
    val unsafeExplicitPath: Boolean
)

/**
 * Чистое правило выбора папки сохранения.
 *
 * На Android 17+ app-specific external (`Android/data/<package>/...`) проходит
 * через FUSE MediaProvider, который на этой версии платформы падает при
 * открытии файлов торрента. Поэтому fallback переносим во внутренний
 * `filesDir/Download`. Явно заданный пользователем путь не перетираем: только
 * возвращаем признак предупреждения.
 */
internal object DownloadPathRules {
    const val ANDROID_17_SDK = 37
    private const val DOWNLOAD_DIR = "Download"

    fun isAffectedOs(sdkInt: Int): Boolean = sdkInt >= ANDROID_17_SDK

    fun internalDownloadDir(filesDir: File): File = File(filesDir, DOWNLOAD_DIR)

    fun isAppSpecificExternal(path: String, packageName: String): Boolean {
        val normalized = path.trim().replace('\\', '/')
        if (normalized.isEmpty() || packageName.isBlank()) return false
        val marker = "/Android/data/$packageName"
        return normalized.endsWith(marker) || normalized.contains("$marker/")
    }

    fun shouldMigrateExternalSavePath(
        path: String,
        sdkInt: Int,
        packageName: String
    ): Boolean = isAffectedOs(sdkInt) && isAppSpecificExternal(path, packageName)

    fun select(
        configuredPath: String,
        sdkInt: Int,
        packageName: String,
        externalFallback: File?,
        filesDir: File,
        usable: (File) -> Boolean
    ): DownloadPathSelection {
        val configured = configuredPath.trim()
        if (configured.isNotEmpty()) {
            val dir = File(configured)
            if (dir.isAbsolute && usable(dir)) {
                return DownloadPathSelection(
                    directory = dir,
                    usedConfiguredPath = true,
                    unsafeExplicitPath = isAffectedOs(sdkInt) &&
                        isAppSpecificExternal(configured, packageName)
                )
            }
        }

        val fallback = if (isAffectedOs(sdkInt) || externalFallback == null) {
            internalDownloadDir(filesDir)
        } else {
            externalFallback
        }
        return DownloadPathSelection(
            directory = fallback,
            usedConfiguredPath = false,
            unsafeExplicitPath = false
        )
    }
}
