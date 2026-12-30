package com.vap.pockettorrent.p2p

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineEventTest {

    @Test
    fun engineEventsContainOnlyJvmPayloadTypes() {
        val eventClasses = EngineEvent::class.java.declaredClasses
            .filter { EngineEvent::class.java.isAssignableFrom(it) }

        assertTrue("EngineEvent должен иметь вложенные data-классы", eventClasses.isNotEmpty())
        eventClasses.forEach { eventClass ->
            eventClass.declaredFields
                .filterNot { it.isSynthetic }
                .forEach { field ->
                    val typeName = field.genericType.typeName
                    assertFalse(
                        "${eventClass.simpleName}.${field.name} содержит SWIG-тип: $typeName",
                        typeName.contains("libtorrent4j") ||
                            typeName.contains(".swig.") ||
                            typeName.endsWith(".entry")
                    )
                    assertFalse(
                        "${eventClass.simpleName}.${field.name} не должен хранить SWIG-объект",
                        field.name in FORBIDDEN_FIELD_NAMES
                    )
                }
        }
    }

    @Test
    fun factoryMapsOnlyExtractedJvmData() {
        val add = EngineEventFactory.addTorrent("hash-add", "ошибка", true)
        assertEquals(EngineEvent.AddTorrent("hash-add", "ошибка", true), add)

        val metadata = EngineEventFactory.metadataReceived(
            infoHash = "hash-meta",
            name = "name",
            totalSize = 10L,
            files = listOf(TorrentFileData(0, "file.bin", 10L)),
            seeds = 1,
            peers = 2
        ) as EngineEvent.MetadataReceived
        assertEquals("hash-meta", metadata.infoHash)
        assertEquals("name", metadata.name)
        assertEquals(10L, metadata.totalSize)
        assertEquals(listOf(TorrentFileData(0, "file.bin", 10L)), metadata.files)
        assertEquals(1, metadata.seeds)
        assertEquals(2, metadata.peers)

        assertEquals(
            EngineEvent.TorrentFinished("hash-done"),
            EngineEventFactory.torrentFinished("hash-done")
        )
        assertEquals(
            EngineEvent.StateChanged("hash-state", "SEEDING", "DOWNLOADING"),
            EngineEventFactory.stateChanged("hash-state", "SEEDING", "DOWNLOADING")
        )
        assertEquals(
            EngineEvent.SaveResumeDataFailed("hash-fail", "error"),
            EngineEventFactory.saveResumeDataFailed("hash-fail", "error")
        )
        assertEquals(
            EngineEvent.TorrentError("hash-error", "error", "file.bin"),
            EngineEventFactory.torrentError("hash-error", "error", "file.bin")
        )

        val resume = EngineEventFactory.saveResumeData(
            infoHash = "hash-resume",
            resumeBytes = byteArrayOf(1, 2, 3),
            torrentBytes = null
        ) as EngineEvent.SaveResumeData
        assertEquals("hash-resume", resume.infoHash)
        assertArrayEquals(byteArrayOf(1, 2, 3), resume.resumeBytes)
        assertEquals(null, resume.torrentBytes)
    }

    private companion object {
        val FORBIDDEN_FIELD_NAMES = setOf(
            "alert",
            "handle",
            "params",
            "torrentInfo",
            "status",
            "sha1Hash",
            "entry"
        )
    }
}
