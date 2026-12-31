package com.vap.pockettorrent.storage

import java.io.File
import java.io.IOException

internal data class TorrentStorageMigrationResult(
    val success: Boolean,
    val filesCopied: Int = 0,
    val filesReused: Int = 0,
    val filesMissing: Int = 0,
    val bytesCopied: Long = 0L,
    val error: String? = null
)

/**
 * Копирует только файлы конкретного торрента из старого savePath в новый,
 * сохраняя относительную структуру. Оригинал не удаляется.
 *
 * Успех возможен только после проверки количества и размера всех скопированных
 * (или уже существующих) файлов. При любой ошибке созданные копии удаляются,
 * старый путь остаётся нетронутым.
 */
internal object TorrentStorageMigrator {

    private data class Task(
        val source: File,
        val target: File,
        val size: Long
    )

    fun migrate(
        oldRoot: File,
        newRoot: File,
        relativePaths: List<String>
    ): TorrentStorageMigrationResult {
        val created = mutableListOf<File>()
        try {
            if (relativePaths.isEmpty()) throw IOException("пустой список файлов торрента")

            val oldCanonical = oldRoot.canonicalFile
            val newCanonical = newRoot.canonicalFile
            if (!oldCanonical.isDirectory) {
                throw IOException("старая папка недоступна: $oldCanonical")
            }
            if (!newCanonical.exists() && !newCanonical.mkdirs()) {
                throw IOException("не удалось создать новую папку: $newCanonical")
            }

            val tasks = mutableListOf<Task>()
            var missing = 0
            var reused = 0
            var requiredBytes = 0L
            val oldPrefix = oldCanonical.path + File.separator
            val newPrefix = newCanonical.path + File.separator

            for (relative in relativePaths.distinct()) {
                val relativeFile = File(relative)
                if (relative.isBlank() || relativeFile.isAbsolute) {
                    throw IOException("недопустимый путь файла: $relative")
                }
                val source = File(oldCanonical, relative).canonicalFile
                val target = File(newCanonical, relative).canonicalFile
                if (!source.path.startsWith(oldPrefix) || !target.path.startsWith(newPrefix)) {
                    throw IOException("путь файла выходит за границы папки: $relative")
                }
                if (!source.isFile) {
                    missing++
                    continue
                }
                if (target.exists()) {
                    if (!target.isFile || target.length() != source.length()) {
                        throw IOException("конфликт в целевой папке: $relative")
                    }
                    reused++
                } else {
                    requiredBytes += source.length()
                    tasks += Task(source, target, source.length())
                }
            }

            if (requiredBytes > newCanonical.usableSpace) {
                throw IOException(
                    "недостаточно места: нужно $requiredBytes, доступно ${newCanonical.usableSpace}"
                )
            }

            var copied = 0
            var copiedBytes = 0L
            for (task in tasks) {
                val parent = task.target.parentFile
                if (parent != null && !parent.exists() && !parent.mkdirs()) {
                    throw IOException("не удалось создать папку: $parent")
                }
                if (task.target.exists()) {
                    if (!task.target.isFile || task.target.length() != task.size) {
                        throw IOException("конфликт в целевой папке: ${task.target.name}")
                    }
                    reused++
                    continue
                }
                created += task.target
                task.source.copyTo(task.target, overwrite = false)
                if (task.target.length() != task.size) {
                    throw IOException("размер копии не совпал: ${task.target.name}")
                }
                copied++
                copiedBytes += task.size
            }

            if (copied + reused + missing != relativePaths.distinct().size) {
                throw IOException("проверка количества файлов не прошла")
            }
            return TorrentStorageMigrationResult(
                success = true,
                filesCopied = copied,
                filesReused = reused,
                filesMissing = missing,
                bytesCopied = copiedBytes
            )
        } catch (t: Throwable) {
            rollback(created, newRoot)
            return TorrentStorageMigrationResult(
                success = false,
                error = t.message ?: t.javaClass.simpleName
            )
        }
    }

    private fun rollback(created: List<File>, newRoot: File) {
        val directories = mutableSetOf<File>()
        created.asReversed().forEach { file ->
            generateSequence(file.parentFile) { it.parentFile }
                .takeWhile { it != newRoot && it.path.startsWith(newRoot.path) }
                .forEach { directories += it }
            file.delete()
        }
        directories.sortedByDescending { it.path.length }.forEach { directory ->
            if (directory.listFiles()?.isEmpty() == true) directory.delete()
        }
    }
}
