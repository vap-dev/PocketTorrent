package com.vap.pockettorrent.data.db

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TorrentDao на in-memory Room (TASKS.md 1.2 P1).
 */
@RunWith(AndroidJUnit4::class)
class TorrentDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var dao: TorrentDao

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.torrentDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun entity(
        hash: String,
        addedAt: Long,
        name: String = "t-$hash",
        totalBytes: Long = 1000,
    ) = TorrentEntity(
        infoHash = hash,
        name = name,
        savePath = "/sdcard/Download",
        totalBytes = totalBytes,
        addedAt = addedAt,
        completedAt = null,
        lastStatus = "downloading",
        pauseReason = null,
    )

    @Test
    fun upsertInsertsAndFinds() = runTest {
        dao.upsert(entity("aaa", 1))
        val found = dao.find("aaa")
        assertEquals("aaa", found?.infoHash)
        assertEquals("t-aaa", found?.name)
        assertEquals(1000L, found?.totalBytes)
        assertNull(dao.find("zzz"))
    }

    @Test
    fun upsertUpdatesExistingRow() = runTest {
        dao.upsert(entity("aaa", 1, name = "old"))
        dao.upsert(entity("aaa", 1, name = "new", totalBytes = 2000))
        val found = dao.find("aaa")
        assertEquals("new", found?.name)
        assertEquals(2000L, found?.totalBytes)
        // одна строка, без дубликата
        assertEquals(1, dao.observeAll().first().size)
    }

    @Test
    fun deleteRemovesByHash() = runTest {
        dao.upsert(entity("aaa", 1))
        dao.upsert(entity("bbb", 2))
        dao.delete("aaa")
        assertNull(dao.find("aaa"))
        assertEquals(listOf("bbb"), dao.observeAll().first().map { it.infoHash })
    }

    @Test
    fun clearRemovesEverything() = runTest {
        dao.upsert(entity("aaa", 1))
        dao.upsert(entity("bbb", 2))
        dao.clear()
        assertEquals(emptyList<TorrentEntity>(), dao.observeAll().first())
    }

    @Test
    fun observeAllOrderedByAddedAtDesc() = runTest {
        dao.upsert(entity("old", 100))
        dao.upsert(entity("new", 300))
        dao.upsert(entity("mid", 200))
        val list = dao.observeAll().first()
        assertEquals(listOf("new", "mid", "old"), list.map { it.infoHash })
    }
}