package com.vap.pockettorrent.p2p

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Идемпотентный перенос старых `filesDir/torrents/<hash>.resume` в
 * `filesDir/resume/`. Если целевой файл уже есть, старый не удаляется и не
 * перезаписывается. При ошибке переноса исходник остаётся на месте.
 */
internal object LegacyResumeMigration {

    private const val RESUME_SUFFIX = ".resume"

    fun migrate(torrentDir: File, resumeDir: File): Int {
        if (!torrentDir.isDirectory) return 0
        val legacy = torrentDir.listFiles { file ->
            file.isFile && file.name.endsWith(RESUME_SUFFIX)
        } ?: return 0
        if (legacy.isEmpty()) return 0

        resumeDir.mkdirs()
        var migrated = 0

        legacy.forEach { old ->
            val target = File(resumeDir, old.name)
            if (target.exists()) return@forEach

            val moved = runCatching {
                Files.move(
                    old.toPath(),
                    target.toPath(),
                    StandardCopyOption.ATOMIC_MOVE
                )
            }.recoverCatching {
                Files.move(old.toPath(), target.toPath())
            }.isSuccess

            if (moved) migrated++
        }

        return migrated
    }
}
