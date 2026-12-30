package com.vap.pockettorrent.p2p

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TorrentMetadataResolverTest {

    @Test
    fun `TorrentInfo wins over cache and room fallback`() {
        val resolved = TorrentMetadataResolver.resolve(
            info = TorrentDisplayMetadata("Sintel", 123L),
            cached = TorrentDisplayMetadata("old", 100L),
            fallback = TorrentDisplayMetadata("room", 90L),
            finished = true,
            totalDone = 80L
        )

        assertEquals(TorrentDisplayMetadata("Sintel", 123L), resolved)
    }

    @Test
    fun `room fallback fills missing name and size`() {
        val resolved = TorrentMetadataResolver.resolve(
            info = null,
            cached = null,
            fallback = TorrentDisplayMetadata("Sintel", 123L),
            finished = true,
            totalDone = 80L
        )

        assertEquals(TorrentDisplayMetadata("Sintel", 123L), resolved)
    }

    @Test
    fun `cached name and room size are merged`() {
        val resolved = TorrentMetadataResolver.resolve(
            info = null,
            cached = TorrentDisplayMetadata("Sintel", 0L),
            fallback = TorrentDisplayMetadata("", 123L),
            finished = true,
            totalDone = 80L
        )

        assertEquals(TorrentDisplayMetadata("Sintel", 123L), resolved)
    }

    @Test
    fun `finished torrent uses totalDone instead of zero when metadata is unavailable`() {
        val resolved = TorrentMetadataResolver.resolve(
            info = null,
            cached = null,
            fallback = null,
            finished = true,
            totalDone = 80L
        )

        assertEquals(TorrentDisplayMetadata("", 80L), resolved)
    }

    @Test
    fun `unfinished torrent does not use downloaded bytes as total`() {
        assertNull(
            TorrentMetadataResolver.resolve(
                info = null,
                cached = null,
                fallback = null,
                finished = false,
                totalDone = 80L
            )
        )
    }

    @Test
    fun `partial info is completed by fallback`() {
        val resolved = TorrentMetadataResolver.resolve(
            info = TorrentDisplayMetadata("", 123L),
            cached = null,
            fallback = TorrentDisplayMetadata("Sintel", 0L),
            finished = true,
            totalDone = 123L
        )

        assertEquals(TorrentDisplayMetadata("Sintel", 123L), resolved)
    }
}
