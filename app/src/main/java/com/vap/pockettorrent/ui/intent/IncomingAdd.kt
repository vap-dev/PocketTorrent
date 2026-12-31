package com.vap.pockettorrent.ui.intent

/**
 * Входящая ссылка из системного `ACTION_VIEW` (SPEC.md 2.1).
 *
 * Манифест объявляет только intent-filter, поэтому без этой обработки
 * `magnet:` и `.torrent` из браузера/проводника фактически не добавлялись.
 */
data class IncomingAddRequest(
    val id: Long,
    val kind: IncomingAddKind
)

sealed interface IncomingAddKind {
    val uri: String

    data class Magnet(override val uri: String) : IncomingAddKind
    data class TorrentFile(override val uri: String) : IncomingAddKind
}

object IncomingAddParser {

    private const val ACTION_VIEW = "android.intent.action.VIEW"
    private const val MIME_TORRENT = "application/x-bittorrent"

    /**
     * Разбирает action/data/type без Android-зависимостей, чтобы правила
     * можно было проверить обычными JVM unit-тестами.
     */
    fun parse(action: String?, data: String?, mimeType: String?): IncomingAddKind? {
        if (action != ACTION_VIEW) return null
        val uri = data?.trim().orEmpty()
        if (uri.isEmpty()) return null

        val scheme = uri.substringBefore(':', missingDelimiterValue = "").lowercase()
        if (scheme == "magnet") {
            return IncomingAddKind.Magnet(uri)
        }

        if (scheme != "content" && scheme != "file") return null

        val normalizedMime = mimeType?.substringBefore(';')?.trim()?.lowercase()
        val path = uri.substringBefore('?').substringBefore('#')
        val torrentHint = normalizedMime == MIME_TORRENT ||
            path.endsWith(".torrent", ignoreCase = true)
        return if (torrentHint) IncomingAddKind.TorrentFile(uri) else null
    }
}
