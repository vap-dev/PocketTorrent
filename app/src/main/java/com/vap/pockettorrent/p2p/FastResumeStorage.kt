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
 * - `filesDir/torrents/<hash>.resume` — данные `saveResumeData`;
 * - `filesDir/torrents/<hash>.torrent` — копия `.torrent`.
 *
 * Запись атомарная: временный файл + `rename`/`Files.move` в пределах одной
 * файловой системы. Все операции сериализованы [Mutex].
 */
class FastResumeStorage(context: Context) {

    private val mutex = Mutex()
    private val rootDir = File(context.filesDir, "torrents")
    private val resumeDir = rootDir
    private val torrentDir = rootDir

    init {
        rootDir.mkdirs()
    }

    suspend fun writeResume(hash: String, bytes: ByteArray) {
        write(resumeDir, resumeFile(hash), bytes)
    }

    suspend fun writeTorrent(hash: String, bytes: ByteArray) {
        write(torrentDir, torrentFile(hash), bytes)
    }

    suspend fun readResume(hash: String): ByteArray? = read(resumeDir, resumeFile(hash))

    suspend fun readTorrent(hash: String): ByteArray? = read(torrentDir, torrentFile(hash))

    suspend fun delete(hash: String) {
        mutex.withLock {
            withContext(Dispatchers.IO) {
                resumeFile(hash).delete()
                torrentFile(hash).delete()
                tempOf(resumeFile(hash)).delete()
                tempOf(torrentFile(hash)).delete()
            }
        }
    }

    /** Список hash, для которых есть `.resume`. */
    suspend fun listHashes(): List<String> = mutex.withLock {
        withContext(Dispatchers.IO) {
            resumeDir.listFiles { file -> file.isFile && file.name.endsWith(RESUME_SUFFIX) }
                ?.map { it.name.removeSuffix(RESUME_SUFFIX) }
                ?.sorted()
                ?: emptyList()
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

    private fun torrentFile(hash: String): File = File(torrentDir, "${sanitize(hash)}$TORRENT_SUFFIX")

    private fun tempOf(target: File): File = File(target.parentFile, "${target.name}.tmp")

    private fun sanitize(hash: String): String =
        hash.replace(Regex("[^A-Za-z0-9_-]"), "_")

    private companion object {
        const val RESUME_SUFFIX = ".resume"
        const val TORRENT_SUFFIX = ".torrent"
    }
}
