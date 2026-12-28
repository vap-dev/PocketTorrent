package com.vap.pockettorrent.data

import com.vap.pockettorrent.data.db.TorrentDao
import com.vap.pockettorrent.data.db.TorrentEntity
import kotlinx.coroutines.flow.Flow

/**
 * Тонкая обёртка над TorrentDao (TASKS.md 1.1 P1).
 * Правила использования — CONTRACTS.md 10.2.
 */
class TorrentRepository(private val dao: TorrentDao) {

    fun observeAll(): Flow<List<TorrentEntity>> = dao.observeAll()

    suspend fun find(infoHash: String): TorrentEntity? = dao.find(infoHash)

    suspend fun upsert(entity: TorrentEntity) = dao.upsert(entity)

    suspend fun delete(infoHash: String) = dao.delete(infoHash)

    suspend fun clear() = dao.clear()
}
