package com.vap.pockettorrent.data

import com.vap.pockettorrent.data.db.TorrentDao
import com.vap.pockettorrent.data.db.TorrentEntity
import com.vap.pockettorrent.p2p.model.TorrentStateUi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Тонкая обёртка над TorrentDao (TASKS.md 1.1 P1).
 * Правила использования — CONTRACTS.md 10.2.
 */
class TorrentRepository(private val dao: TorrentDao) {

    private val syncMutex = Mutex()
    private val syncedEntities = mutableMapOf<String, TorrentEntity>()
    private var knownHashes: Set<String> = emptySet()

    fun observeAll(): Flow<List<TorrentEntity>> = dao.observeAll()

    suspend fun find(infoHash: String): TorrentEntity? = dao.find(infoHash)

    suspend fun upsert(entity: TorrentEntity) = syncMutex.withLock {
        dao.upsert(entity)
        syncedEntities[entity.infoHash] = entity
        knownHashes = knownHashes + entity.infoHash
    }

    suspend fun updateSavePath(infoHash: String, savePath: String) = syncMutex.withLock {
        dao.updateSavePath(infoHash, savePath)
        syncedEntities[infoHash]?.let { entity ->
            syncedEntities[infoHash] = entity.copy(savePath = savePath)
        }
    }

    /**
     * Синхронизирует задачи движка с Room. Сервис вызывает её при значимых
     * изменениях engine.torrents (с троттлингом), поэтому Room не зависит от
     * открытого экрана.
     *
     * Удаляются только hash, которые уже были синхронизированы в этом процессе:
     * первое пустое состояние движка (до восстановления сессии) не должно
     * вычищать сохранённую историю.
     */
    suspend fun syncFromEngine(states: List<TorrentStateUi>) = syncMutex.withLock {
        val present = states.mapTo(HashSet()) { it.infoHash }

        (knownHashes - present).forEach { hash ->
            dao.delete(hash)
            syncedEntities.remove(hash)
        }

        states.forEach { state ->
            val entity = state.toEntity()
            if (syncedEntities[state.infoHash] != entity) {
                dao.upsert(entity)
                syncedEntities[state.infoHash] = entity
            }
        }

        knownHashes = present
    }

    suspend fun delete(infoHash: String) = syncMutex.withLock {
        dao.delete(infoHash)
        syncedEntities.remove(infoHash)
        knownHashes = knownHashes - infoHash
    }

    suspend fun clear() = syncMutex.withLock {
        dao.clear()
        syncedEntities.clear()
        knownHashes = emptySet()
    }

    private fun TorrentStateUi.toEntity(): TorrentEntity = TorrentEntity(
        infoHash = infoHash,
        name = name,
        savePath = savePath,
        totalBytes = totalBytes,
        addedAt = addedAt,
        completedAt = completedAt,
        lastStatus = status.name,
        pauseReason = pauseReason?.name
    )
}
