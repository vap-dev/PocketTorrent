package com.vap.pockettorrent.p2p

/**
 * `TorrentStatus.activeDuration()` в libtorrent4j уже возвращает миллисекунды.
 * Раньше движок дополнительно умножал значение на 1000, и в деталях
 * «Время загрузки» показывало часы вместо секунд.
 */
object TorrentDurationRules {

    fun activeTimeMillis(rawFromLibtorrent: Long): Long =
        rawFromLibtorrent.coerceAtLeast(0L)
}
