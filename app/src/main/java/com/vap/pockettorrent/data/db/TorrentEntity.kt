package com.vap.pockettorrent.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Строка таблицы torrents (CONTRACTS.md 10.1).
 * lastStatus/pauseReason хранятся как String (имена enum из domain/engine).
 */
@Entity(tableName = "torrents")
data class TorrentEntity(
    @PrimaryKey val infoHash: String,
    val name: String,
    val savePath: String,
    val totalBytes: Long,
    val addedAt: Long,
    val completedAt: Long?,
    val lastStatus: String,
    val pauseReason: String?,
)
