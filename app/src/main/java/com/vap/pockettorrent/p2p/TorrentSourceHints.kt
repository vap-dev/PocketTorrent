package com.vap.pockettorrent.p2p

/**
 * Трекеры и web-seed'ы из верхнего уровня `.torrent`.
 *
 * `TorrentInfo(byte[])` в libtorrent4j 2.1.0-39 разбирает только словарь
 * `info`, поэтому `announce`, `announce-list` и `url-list` теряются.
 * Без них torrent без DHT не выходит на трекер и не скачивается.
 */
data class TorrentSourceHints(
    val trackers: List<String>,
    val webSeeds: List<String>
) {
    companion object {
        val EMPTY = TorrentSourceHints(emptyList(), emptyList())
    }
}

object TorrentSourceHintsReader {

    fun read(torrentBytes: ByteArray): TorrentSourceHints =
        runCatching { Parser(torrentBytes).read() }.getOrDefault(TorrentSourceHints.EMPTY)

    private class Parser(private val data: ByteArray) {

        private var position = 0

        fun read(): TorrentSourceHints {
            expect('d')
            var announce: String? = null
            var announceList: List<String>? = null
            var urlList = emptyList<String>()

            while (peek() != 'e') {
                when (readString()) {
                    "announce" -> announce = readString()
                    "announce-list" -> announceList = readStringList()
                    "url-list" -> urlList = readStringList()
                    else -> skipValue()
                }
            }
            expect('e')

            val trackers = announceList?.takeIf { it.isNotEmpty() }
                ?: listOfNotNull(announce)
            return TorrentSourceHints(
                trackers = trackers.distinct(),
                webSeeds = urlList.distinct()
            )
        }

        private fun readStringList(): List<String> {
            val result = mutableListOf<String>()
            when (peek()) {
                'l' -> {
                    position += 1
                    while (peek() != 'e') {
                        when (peek()) {
                            'l' -> {
                                position += 1
                                while (peek() != 'e') {
                                    result += readString()
                                }
                                expect('e')
                            }

                            in '0'..'9' -> result += readString()
                            else -> {
                                skipValue()
                            }
                        }
                    }
                    expect('e')
                }

                in '0'..'9' -> result += readString()
                else -> skipValue()
            }
            return result.filter { it.isNotBlank() }
        }

        private fun skipValue(depth: Int = 0) {
            if (depth > MAX_DEPTH) throw IllegalArgumentException("bencode depth exceeded")
            when (peek()) {
                'i' -> {
                    position += 1
                    until('e')
                    position += 1
                }

                'l' -> {
                    position += 1
                    while (peek() != 'e') skipValue(depth + 1)
                    position += 1
                }

                'd' -> {
                    position += 1
                    while (peek() != 'e') {
                        skipString()
                        skipValue(depth + 1)
                    }
                    position += 1
                }

                in '0'..'9' -> skipString()
                else -> throw IllegalArgumentException("invalid bencode")
            }
        }

        private fun skipString() {
            val length = readLength()
            if (length < 0 || position + length > data.size) {
                throw IllegalArgumentException("bencode string out of bounds")
            }
            position += length
        }

        private fun readString(): String {
            val length = readLength()
            if (length < 0 || position + length > data.size) {
                throw IllegalArgumentException("bencode string out of bounds")
            }
            val value = String(data, position, length, Charsets.UTF_8)
            position += length
            return value
        }

        private fun readLength(): Int {
            val start = position
            while (position < data.size && data[position].toInt().toChar() in '0'..'9') {
                position += 1
            }
            if (start == position || position >= data.size || data[position] != ':'.code.toByte()) {
                throw IllegalArgumentException("invalid bencode length")
            }
            val length = String(data, start, position - start).toIntOrNull()
            position += 1
            return length ?: throw IllegalArgumentException("bencode length overflow")
        }

        private fun peek(): Char {
            if (position >= data.size) throw IllegalArgumentException("unexpected end of bencode")
            return data[position].toInt().toChar()
        }

        private fun expect(expected: Char) {
            if (peek() != expected) throw IllegalArgumentException("expected $expected")
            position += 1
        }

        private fun until(char: Char) {
            while (position < data.size && data[position] != char.code.toByte()) {
                position += 1
            }
            if (position >= data.size) throw IllegalArgumentException("unterminated bencode integer")
        }

        companion object {
            private const val MAX_DEPTH = 64
        }
    }
}
