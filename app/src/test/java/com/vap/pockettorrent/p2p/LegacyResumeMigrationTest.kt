package com.vap.pockettorrent.p2p

import java.io.File
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LegacyResumeMigrationTest {

    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun `moves legacy resume into dedicated directory`() {
        val torrents = temp.newFolder("torrents")
        val resume = File(temp.root, "resume")
        val old = File(torrents, "abc.resume").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val torrent = File(torrents, "abc.torrent").apply { writeBytes(byteArrayOf(9)) }

        assertEquals(1, LegacyResumeMigration.migrate(torrents, resume))

        val target = File(resume, "abc.resume")
        assertTrue(target.isFile)
        assertArrayEquals(byteArrayOf(1, 2, 3), target.readBytes())
        assertFalse(old.exists())
        assertTrue(torrent.isFile)
    }

    @Test
    fun `migration is idempotent`() {
        val torrents = temp.newFolder("torrents")
        val resume = File(temp.root, "resume")
        File(torrents, "abc.resume").writeBytes(byteArrayOf(1))
        val first = LegacyResumeMigration.migrate(torrents, resume)
        val second = LegacyResumeMigration.migrate(torrents, resume)

        assertEquals(1, first)
        assertEquals(0, second)
        assertTrue(File(resume, "abc.resume").isFile)
    }

    @Test
    fun `existing target is not overwritten and legacy file is preserved`() {
        val torrents = temp.newFolder("torrents")
        val resume = temp.newFolder("resume")
        val legacy = File(torrents, "abc.resume").apply { writeBytes(byteArrayOf(1)) }
        val target = File(resume, "abc.resume").apply { writeBytes(byteArrayOf(2)) }

        assertEquals(0, LegacyResumeMigration.migrate(torrents, resume))

        assertArrayEquals(byteArrayOf(2), target.readBytes())
        assertArrayEquals(byteArrayOf(1), legacy.readBytes())
    }

    @Test
    fun `missing legacy directory is a no-op`() {
        val resume = temp.newFolder("resume")
        assertEquals(0, LegacyResumeMigration.migrate(File(temp.root, "missing"), resume))
    }
}
