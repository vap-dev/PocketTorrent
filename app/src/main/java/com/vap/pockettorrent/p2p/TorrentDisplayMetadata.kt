package com.vap.pockettorrent.p2p

/**
 * Имя и полный размер торрента для UI. Приоритет источников:
 * TorrentInfo -> кэш движка -> запись Room -> totalDone для завершённых.
 */
data class TorrentDisplayMetadata(
    val name: String,
    val totalBytes: Long
)

internal object TorrentMetadataResolver {

    fun resolve(
        info: TorrentDisplayMetadata?,
        cached: TorrentDisplayMetadata?,
        fallback: TorrentDisplayMetadata?,
        finished: Boolean,
        totalDone: Long
    ): TorrentDisplayMetadata? {
        val name = sequenceOf(info?.name, cached?.name, fallback?.name)
            .filterNotNull()
            .firstOrNull { it.isNotBlank() }
            .orEmpty()

        val totalBytes = sequenceOf(
            info?.totalBytes,
            cached?.totalBytes,
            fallback?.totalBytes
        )
            .filterNotNull()
            .firstOrNull { it > 0L }
            ?: if (finished) totalDone else 0L

        if (name.isBlank() && totalBytes <= 0L) return null
        return TorrentDisplayMetadata(name = name, totalBytes = totalBytes)
    }
}
