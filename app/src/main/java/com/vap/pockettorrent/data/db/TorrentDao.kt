package com.vap.pockettorrent.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface TorrentDao {

    @Query("SELECT * FROM torrents ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<TorrentEntity>>

    @Query("SELECT * FROM torrents WHERE infoHash = :hash")
    suspend fun find(hash: String): TorrentEntity?

    @Upsert
    suspend fun upsert(entity: TorrentEntity)

    @Query("UPDATE torrents SET savePath = :savePath WHERE infoHash = :hash")
    suspend fun updateSavePath(hash: String, savePath: String)

    @Query("DELETE FROM torrents WHERE infoHash = :hash")
    suspend fun delete(hash: String)

    @Query("DELETE FROM torrents")
    suspend fun clear()
}
