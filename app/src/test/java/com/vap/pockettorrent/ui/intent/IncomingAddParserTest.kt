package com.vap.pockettorrent.ui.intent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IncomingAddParserTest {

    private val view = "android.intent.action.VIEW"

    @Test
    fun viewMagnetIsAccepted() {
        val parsed = IncomingAddParser.parse(
            action = view,
            data = "magnet:?xt=urn:btih:0123456789abcdef0123456789abcdef01234567&dn=Sintel",
            mimeType = null
        )
        assertEquals(
            IncomingAddKind.Magnet(
                "magnet:?xt=urn:btih:0123456789abcdef0123456789abcdef01234567&dn=Sintel"
            ),
            parsed
        )
    }

    @Test
    fun contentTorrentWithMimeIsAccepted() {
        val uri = "content://com.example.files/document/42"
        val parsed = IncomingAddParser.parse(
            action = view,
            data = uri,
            mimeType = "application/x-bittorrent"
        )
        assertEquals(IncomingAddKind.TorrentFile(uri), parsed)
    }

    @Test
    fun fileTorrentWithoutMimeIsAcceptedByExtension() {
        val uri = "file:///sdcard/Download/Sintel.torrent"
        val parsed = IncomingAddParser.parse(
            action = view,
            data = uri,
            mimeType = "application/octet-stream"
        )
        assertEquals(IncomingAddKind.TorrentFile(uri), parsed)
    }

    @Test
    fun unrelatedContentIsIgnored() {
        assertNull(
            IncomingAddParser.parse(
                action = view,
                data = "content://com.example.files/document/42",
                mimeType = "image/png"
            )
        )
        assertNull(
            IncomingAddParser.parse(
                action = view,
                data = "https://example.org/file.torrent",
                mimeType = "application/x-bittorrent"
            )
        )
    }

    @Test
    fun nonViewActionIsIgnored() {
        assertNull(
            IncomingAddParser.parse(
                action = "android.intent.action.MAIN",
                data = "magnet:?xt=urn:btih:0123456789abcdef0123456789abcdef01234567",
                mimeType = null
            )
        )
    }

    @Test
    fun missingDataIsIgnored() {
        assertNull(IncomingAddParser.parse(view, null, "application/x-bittorrent"))
        assertNull(IncomingAddParser.parse(view, "   ", "application/x-bittorrent"))
    }
}
