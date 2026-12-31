package com.vap.pockettorrent.p2p

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TorrentSourceHintsReaderTest {

    @Test
    fun readsAnnounceAndUrlList() {
        val torrent = bencode(
            mapOf(
                "announce" to "udp://tracker.example:1337/announce",
                "info" to mapOf(
                    "name" to "test",
                    "piece length" to 16384,
                    "pieces" to "01234567890123456789",
                    "length" to 1
                ),
                "url-list" to "https://seed.example/files/"
            )
        )
        val hints = TorrentSourceHintsReader.read(torrent)
        assertEquals(listOf("udp://tracker.example:1337/announce"), hints.trackers)
        assertEquals(listOf("https://seed.example/files/"), hints.webSeeds)
    }

    @Test
    fun readsAnnounceListTiersAndListUrlSeeds() {
        val torrent = bencode(
            mapOf(
                "announce" to "udp://fallback.example:1337/announce",
                "announce-list" to listOf(
                    listOf("udp://tier1.example:1337/announce", "https://tier1.example/announce"),
                    listOf("udp://tier2.example:1337/announce")
                ),
                "info" to mapOf("name" to "test"),
                "url-list" to listOf("https://seed1.example/", "https://seed2.example/")
            )
        )
        val hints = TorrentSourceHintsReader.read(torrent)
        assertEquals(
            listOf(
                "udp://tier1.example:1337/announce",
                "https://tier1.example/announce",
                "udp://tier2.example:1337/announce"
            ),
            hints.trackers
        )
        assertEquals(
            listOf("https://seed1.example/", "https://seed2.example/"),
            hints.webSeeds
        )
    }

    @Test
    fun announceListOverridesSingleAnnounce() {
        val torrent = bencode(
            mapOf(
                "announce" to "udp://old.example:1337/announce",
                "announce-list" to listOf(listOf("udp://new.example:1337/announce")),
                "info" to mapOf("name" to "test")
            )
        )
        assertEquals(
            listOf("udp://new.example:1337/announce"),
            TorrentSourceHintsReader.read(torrent).trackers
        )
    }

    @Test
    fun skipsLargeNestedInfoDictionary() {
        val pieces = "x".repeat(100_000)
        val torrent = bencode(
            mapOf(
                "announce" to "udp://tracker.example:1337/announce",
                "info" to mapOf(
                    "files" to listOf(
                        mapOf("length" to 123, "path" to listOf("dir", "file.bin")),
                        mapOf("length" to 456, "path" to listOf("other.bin"))
                    ),
                    "name" to "large",
                    "piece length" to 16384,
                    "pieces" to pieces
                )
            )
        )
        assertEquals(
            listOf("udp://tracker.example:1337/announce"),
            TorrentSourceHintsReader.read(torrent).trackers
        )
    }

    @Test
    fun malformedOrMissingMetadataReturnsEmptyHints() {
        val malformed = TorrentSourceHintsReader.read("d4:info".toByteArray())
        assertTrue(malformed.trackers.isEmpty())
        assertTrue(malformed.webSeeds.isEmpty())

        val noHints = TorrentSourceHintsReader.read(
            bencode(mapOf("info" to mapOf("name" to "only-info")))
        )
        assertTrue(noHints.trackers.isEmpty())
        assertTrue(noHints.webSeeds.isEmpty())
    }

    private fun bencode(value: Any?): ByteArray = when (value) {
        is Int -> "i${value}e".toByteArray()
        is String -> "${value.toByteArray().size}:$value".toByteArray()
        is List<*> -> ("l" + value.joinToString("") { bencode(it).toString(Charsets.ISO_8859_1) } + "e")
            .toByteArray(Charsets.ISO_8859_1)

        is Map<*, *> -> {
            val sorted = value.entries.sortedBy { it.key.toString() }
            val body = sorted.joinToString("") {
                bencode(it.key.toString()).toString(Charsets.ISO_8859_1) +
                    bencode(it.value).toString(Charsets.ISO_8859_1)
            }
            ("d$body" + "e").toByteArray(Charsets.ISO_8859_1)
        }

        else -> error("unsupported value")
    }
}
