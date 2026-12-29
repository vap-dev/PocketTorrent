package com.vap.pockettorrent.ui.add

import com.vap.pockettorrent.p2p.model.FilePriorityUi
import com.vap.pockettorrent.p2p.model.PreviewState
import java.net.URI
import java.net.URLDecoder

enum class AddLinkKind {
    MAGNET,
    TORRENT_URL
}

enum class AddInputError {
    EMPTY,
    UNSUPPORTED,
    INVALID_MAGNET,
    INVALID_URL
}

/**
 * Чистые правила экрана «Новый торрент» (CONTRACTS.md 13.2).
 * Не зависят от Android, чтобы их можно было проверить unit-тестами.
 */
object AddTorrentValidation {

    /** Защитный лимит для .torrent-файла, прочитанного из SAF или скачанного по URL. */
    const val MAX_TORRENT_BYTES = 10 * 1024 * 1024

    fun validateLink(input: String): AddInputError? {
        val value = input.trim()
        if (value.isEmpty()) return AddInputError.EMPTY

        return when {
            value.startsWith(MAGNET_PREFIX, ignoreCase = true) ->
                if (hasMagnetInfoHash(value)) null else AddInputError.INVALID_MAGNET

            value.startsWith("http://", ignoreCase = true) ||
                value.startsWith("https://", ignoreCase = true) ->
                if (isValidTorrentUrl(value)) null else AddInputError.INVALID_URL

            else -> AddInputError.UNSUPPORTED
        }
    }

    fun linkKind(input: String): AddLinkKind? {
        if (validateLink(input) != null) return null
        return if (input.trim().startsWith(MAGNET_PREFIX, ignoreCase = true)) {
            AddLinkKind.MAGNET
        } else {
            AddLinkKind.TORRENT_URL
        }
    }

    fun canStart(
        preview: PreviewState,
        selectedFiles: Map<Int, Boolean>,
        savePath: String
    ): Boolean {
        val ready = preview as? PreviewState.Ready ?: return false
        if (savePath.isBlank()) return false
        if (ready.files.none { selectedFiles[it.index] == true }) return false
        return selectedBytes(ready, selectedFiles) <= ready.freeSpaceBytes
    }

    fun selectedBytes(
        preview: PreviewState.Ready,
        selectedFiles: Map<Int, Boolean>
    ): Long = preview.files
        .filter { selectedFiles[it.index] == true }
        .sumOf { it.size }

    fun priorities(
        preview: PreviewState.Ready,
        selectedFiles: Map<Int, Boolean>
    ): Map<Int, FilePriorityUi> = preview.files.associate { file ->
        val selected = selectedFiles[file.index] == true
        file.index to if (selected) file.priority else FilePriorityUi.SKIP
    }

    private fun hasMagnetInfoHash(uri: String): Boolean {
        val query = uri.substringAfter('?', missingDelimiterValue = "")
        if (query.isEmpty()) return false

        return query.split('&').any { part ->
            val name = part.substringBefore('=', missingDelimiterValue = "")
            val rawValue = part.substringAfter('=', missingDelimiterValue = "")
            val value = runCatching {
                URLDecoder.decode(rawValue, Charsets.UTF_8.name())
            }.getOrDefault(rawValue)
            val isXt = name.equals("xt", ignoreCase = true) ||
                name.startsWith("xt.", ignoreCase = true)
            val isInfoHash = value.startsWith("urn:btih:", ignoreCase = true) ||
                value.startsWith("urn:btmh:", ignoreCase = true)
            isXt && isInfoHash && value.substringAfter(':', missingDelimiterValue = "").isNotBlank()
        }
    }

    private fun isValidTorrentUrl(value: String): Boolean = runCatching {
        val uri = URI(value)
        val scheme = uri.scheme?.lowercase()
        (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
    }.getOrDefault(false)

    private const val MAGNET_PREFIX = "magnet:?"
}
