package com.vap.pockettorrent.storage

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TorrentStorageMigratorTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `copies nested files, verifies sizes and keeps original`() {
        val oldRoot = tempFolder.newFolder("old")
        val newRoot = tempFolder.newFolder("new")
        write(oldRoot, "folder/a.bin", ByteArray(10) { 1 })
        write(oldRoot, "b.txt", "hello".toByteArray())

        val result = TorrentStorageMigrator.migrate(
            oldRoot = oldRoot,
            newRoot = newRoot,
            relativePaths = listOf("folder/a.bin", "b.txt")
        )

        assertTrue(result.error, result.success)
        assertEquals(2, result.filesCopied)
        assertEquals(0, result.filesReused)
        assertEquals(0, result.filesMissing)
        assertEquals(15L, result.bytesCopied)
        assertEquals(10L, File(newRoot, "folder/a.bin").length())
        assertEquals("hello", File(newRoot, "b.txt").readText())
        assertTrue(File(oldRoot, "folder/a.bin").isFile)
        assertTrue(File(oldRoot, "b.txt").isFile)
    }

    @Test
    fun `existing identical target is reused and partial recovery is idempotent`() {
        val oldRoot = tempFolder.newFolder("old")
        val newRoot = tempFolder.newFolder("new")
        write(oldRoot, "a.bin", ByteArray(7))
        write(oldRoot, "b.bin", ByteArray(9))
        write(newRoot, "a.bin", ByteArray(7))

        val result = TorrentStorageMigrator.migrate(
            oldRoot = oldRoot,
            newRoot = newRoot,
            relativePaths = listOf("a.bin", "b.bin")
        )

        assertTrue(result.error, result.success)
        assertEquals(1, result.filesCopied)
        assertEquals(1, result.filesReused)
        assertEquals(9L, result.bytesCopied)
    }

    @Test
    fun `target conflict rolls back created files and keeps old path`() {
        val oldRoot = tempFolder.newFolder("old")
        val newRoot = tempFolder.newFolder("new")
        write(oldRoot, "a.bin", ByteArray(5))
        write(oldRoot, "dir/b.bin", ByteArray(6))
        write(newRoot, "dir", ByteArray(1))

        val result = TorrentStorageMigrator.migrate(
            oldRoot = oldRoot,
            newRoot = newRoot,
            relativePaths = listOf("a.bin", "dir/b.bin")
        )

        assertFalse(result.success)
        assertFalse(File(newRoot, "a.bin").exists())
        assertFalse(File(newRoot, "dir/b.bin").exists())
        assertEquals(5L, File(oldRoot, "a.bin").length())
        assertEquals(6L, File(oldRoot, "dir/b.bin").length())
    }

    @Test
    fun `different existing target file fails without overwriting it`() {
        val oldRoot = tempFolder.newFolder("old")
        val newRoot = tempFolder.newFolder("new")
        write(oldRoot, "a.bin", ByteArray(5) { 7 })
        write(newRoot, "a.bin", ByteArray(3) { 1 })

        val result = TorrentStorageMigrator.migrate(
            oldRoot = oldRoot,
            newRoot = newRoot,
            relativePaths = listOf("a.bin")
        )

        assertFalse(result.success)
        assertEquals(3L, File(newRoot, "a.bin").length())
        assertEquals(5L, File(oldRoot, "a.bin").length())
    }

    @Test
    fun `missing source files are counted but do not block metadata migration`() {
        val oldRoot = tempFolder.newFolder("old")
        val newRoot = tempFolder.newFolder("new")
        write(oldRoot, "present.bin", ByteArray(4))

        val result = TorrentStorageMigrator.migrate(
            oldRoot = oldRoot,
            newRoot = newRoot,
            relativePaths = listOf("present.bin", "missing.bin")
        )

        assertTrue(result.error, result.success)
        assertEquals(1, result.filesCopied)
        assertEquals(1, result.filesMissing)
    }

    @Test
    fun `absolute relative path is rejected`() {
        val oldRoot = tempFolder.newFolder("old")
        val newRoot = tempFolder.newFolder("new")

        val result = TorrentStorageMigrator.migrate(
            oldRoot = oldRoot,
            newRoot = newRoot,
            relativePaths = listOf("/etc/passwd")
        )

        assertFalse(result.success)
    }

    private fun write(root: File, relative: String, bytes: ByteArray) {
        val file = File(root, relative)
        file.parentFile?.mkdirs()
        file.writeBytes(bytes)
    }
}
