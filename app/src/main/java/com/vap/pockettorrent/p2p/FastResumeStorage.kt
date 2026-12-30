package com.vap.pockettorrent.p2p

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Хранилище fastresume-данных движка.
 *
 * Файлы лежат во внутренней директории приложения:
 * - `filesDir/resume/<hash>.resume` — данные `saveResumeData`;
 * - `filesDir/torrents/<hash>.torrent` — копия `.torrent`.
 *
 * Старые `.resume` из `filesDir/torrents` переносятся идемпотентно при
 * первом обращении и не удаляются, если целевой файл уже существует.
 *
 * Запись атомарная: временный файл + `rename`/`Files.move` в пределах одной
 * файловой системы. Все операции сериализованы [Mutex].
 */
class FastResumeStorage(context: Context) {

    private val mutex = Mutex()
    private val torrentDir = File(context.filesDir, "torrents")
    private val resumeDir = File(context.filesDir, "resume")

    init {
        torrentDir.mkdirs()
        resumeDir.mkdirs()
    }

    suspend fun writeResume(hash: String, bytes: ByteArray) {
        write(resumeDir, resumeFile(hash), bytes)
    }

    suspend fun writeTorrent(hash: String, bytes: ByteArray) {
        write(torrentDir, torrentFile(hash), bytes)
    }

    suspend fun readResume(hash: String): ByteArray? = mutex.withLock {
        withContext(Dispatchers.IO) {
            val target = resumeFile(hash)
            if (target.isFile) return@withContext target.readBytes()

            val legacy = legacyResumeFile(hash)
            if (!legacy.isFile) return@withContext null

            LegacyResumeMigration.migrate(torrentDir, resumeDir)
            if (target.isFile) target.readBytes() else legacy.readBytes()
        }
    }

    suspend fun readTorrent(hash: String): ByteArray? = read(torrentDir, torrentFile(hash))

    suspend fun delete(hash: String) {
        mutex.withLock {
            withContext(Dispatchers.IO) {
                resumeFile(hash).delete()
                legacyResumeFile(hash).delete()
                torrentFile(hash).delete()
                tempOf(resumeFile(hash)).delete()
                tempOf(legacyResumeFile(hash)).delete()
                tempOf(torrentFile(hash)).delete()
            }
        }
    }

    /** Список hash, для которых есть `.resume`; старые файлы сначала переносятся. */
    suspend fun listHashes(): List<String> = mutex.withLock {
        withContext(Dispatchers.IO) {
            LegacyResumeMigration.migrate(torrentDir, resumeDir)

            val current = resumeDir.listFiles { file ->
                file.isFile && file.name.endsWith(RESUME_SUFFIX)
            } ?: emptyArray()
            val legacy = torrentDir.listFiles { file ->
                file.isFile && file.name.endsWith(RESUME_SUFFIX)
            } ?: emptyArray()

            (current + legacy)
                .map { it.name.removeSuffix(RESUME_SUFFIX) }
                .distinct()
                .sorted()
        }
    }

    private suspend fun write(dir: File, target: File, bytes: ByteArray) {
        mutex.withLock {
            withContext(Dispatchers.IO) {
                writeAtomic(dir, target, bytes)
            }
        }
    }

    private suspend fun read(dir: File, target: File): ByteArray? = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (target.isFile) target.readBytes() else null
        }
    }

    private fun writeAtomic(dir: File, target: File, bytes: ByteArray) {
        dir.mkdirs()
        val tmp = tempOf(target)
        FileOutputStream(tmp).use { out ->
            out.write(bytes)
            out.flush()
            out.fd.sync()
        }
        try {
            Files.move(
                tmp.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE
            )
        } catch (e: IOException) {
            // Некоторые ФС не поддерживают ATOMIC_MOVE — падаем на обычный rename.
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } finally {
            if (tmp.exists()) tmp.delete()
        }
    }

    private fun resumeFile(hash: String): File = File(resumeDir, "${sanitize(hash)}$RESUME_SUFFIX")

    private fun legacyResumeFile(hash: String): File =
        File(torrentDir, "${sanitize(hash)}$RESUME_SUFFIX")

    private fun torrentFile(hash: String): File = File(torrentDir, "${sanitize(hash)}$TORRENT_SUFFIX")

    private fun tempOf(target: File): File = File(target.parentFile, "${target.name}.tmp")

    private fun sanitize(hash: String): String =
        hash.replace(Regex("[^A-Za-z0-9_-]"), "_")

    private companion object {
        const val RESUME_SUFFIX = ".resume"
        const val TORRENT_SUFFIX = ".torrent"
    }
}
