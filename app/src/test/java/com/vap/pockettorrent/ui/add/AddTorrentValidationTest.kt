package com.vap.pockettorrent.ui.add

import com.vap.pockettorrent.p2p.model.FilePriorityUi
import com.vap.pockettorrent.p2p.model.PreviewFile
import com.vap.pockettorrent.p2p.model.PreviewState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AddTorrentValidationTest {

    private val ready = PreviewState.Ready(
        infoHash = "hash",
        name = "test",
        totalSize = 1_000,
        files = listOf(
            PreviewFile(index = 0, path = "a.bin", size = 600),
            PreviewFile(index = 1, path = "b.bin", size = 400)
        ),
        seeds = 1,
        peers = 2,
        freeSpaceBytes = 700,
        savePath = "/tmp"
    )

    @Test
    fun acceptsMagnetWithBtihAndBtmh() {
        assertNull(AddTorrentValidation.validateLink("magnet:?xt=urn:btih:0123456789abcdef"))
        assertNull(AddTorrentValidation.validateLink("magnet:?dn=test&xt=urn:btmh:1220abcd"))
        assertEquals(AddLinkKind.MAGNET, AddTorrentValidation.linkKind("magnet:?xt=urn:btih:abc"))
    }

    @Test
    fun rejectsMagnetWithoutInfoHash() {
        assertEquals(
            AddInputError.INVALID_MAGNET,
            AddTorrentValidation.validateLink("magnet:?dn=only-name")
        )
        assertEquals(
            AddInputError.INVALID_MAGNET,
            AddTorrentValidation.validateLink("magnet:?xt=urn:sha1:abc")
        )
    }

    @Test
    fun acceptsOnlyHttpAndHttpsUrls() {
        assertNull(AddTorrentValidation.validateLink("https://example.com/file.torrent"))
        assertNull(AddTorrentValidation.validateLink("http://example.com/file.torrent?x=1"))
        assertEquals(
            AddLinkKind.TORRENT_URL,
            AddTorrentValidation.linkKind("https://example.com/file.torrent")
        )
        assertEquals(
            AddInputError.UNSUPPORTED,
            AddTorrentValidation.validateLink("ftp://example.com/file.torrent")
        )
        assertEquals(
            AddInputError.INVALID_URL,
            AddTorrentValidation.validateLink("https://")
        )
    }

    @Test
    fun reportsEmptyInput() {
        assertEquals(AddInputError.EMPTY, AddTorrentValidation.validateLink("   "))
        assertNull(AddTorrentValidation.linkKind(""))
    }

    @Test
    fun canStartOnlyWhenFilesFitAndPathSet() {
        val selectedFirst = mapOf(0 to true, 1 to false)
        assertTrue(AddTorrentValidation.canStart(ready, selectedFirst, "/tmp"))
        assertEquals(600L, AddTorrentValidation.selectedBytes(ready, selectedFirst))

        val selectedBoth = mapOf(0 to true, 1 to true)
        assertFalse(AddTorrentValidation.canStart(ready, selectedBoth, "/tmp"))

        val selectedNone = mapOf(0 to false, 1 to false)
        assertFalse(AddTorrentValidation.canStart(ready, selectedNone, "/tmp"))
        assertFalse(AddTorrentValidation.canStart(ready, selectedFirst, " "))
        assertFalse(AddTorrentValidation.canStart(PreviewState.Idle, selectedFirst, "/tmp"))
    }

    @Test
    fun prioritiesMarkUnselectedFilesAsSkip() {
        val priorities = AddTorrentValidation.priorities(
            ready,
            mapOf(0 to true, 1 to false)
        )
        assertEquals(FilePriorityUi.NORMAL, priorities[0])
        assertEquals(FilePriorityUi.SKIP, priorities[1])
    }
}
