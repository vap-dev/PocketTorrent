package com.vap.pockettorrent.p2p

/**
 * JVM-снимок данных libtorrent-alert'а.
 *
 * В событиях намеренно нет SWIG-объектов (`TorrentHandle`, `TorrentInfo`,
 * `AddTorrentParams`, `Sha1Hash`, `entry` и т.п.). Alert-callback освобождает
 * их сразу после возврата, поэтому всё, что нужно движку, извлекается в
 * callback и передаётся дальше только как обычные Kotlin/JVM-данные.
 */
sealed interface EngineEvent {
    data class AddTorrent(
        val infoHash: String?,
        val errorMessage: String,
        val isError: Boolean
    ) : EngineEvent

    data class MetadataReceived(
        val infoHash: String,
        val name: String,
        val totalSize: Long,
        val files: List<TorrentFileData>,
        val seeds: Int,
        val peers: Int
    ) : EngineEvent

    data class TorrentFinished(val infoHash: String) : EngineEvent

    data class StateChanged(
        val infoHash: String,
        val state: String,
        val prevState: String
    ) : EngineEvent

    data class SaveResumeData(
        val infoHash: String,
        val resumeBytes: ByteArray?,
        val torrentBytes: ByteArray?
    ) : EngineEvent

    data class SaveResumeDataFailed(
        val infoHash: String?,
        val errorMessage: String
    ) : EngineEvent

    data class TorrentError(
        val infoHash: String,
        val errorMessage: String,
        val filename: String
    ) : EngineEvent
}

/** Файл торрента, извлечённый из libtorrent до возврата из alert-callback. */
data class TorrentFileData(
    val index: Int,
    val path: String,
    val size: Long
)

/**
 * Чистый JVM-маппинг извлечённых данных в [EngineEvent]. Не принимает
 * libtorrent4j/SWIG-типы и поэтому проверяется обычным unit-тестом.
 */
internal object EngineEventFactory {
    fun addTorrent(infoHash: String?, errorMessage: String, isError: Boolean): EngineEvent =
        EngineEvent.AddTorrent(infoHash, errorMessage, isError)

    fun metadataReceived(
        infoHash: String,
        name: String,
        totalSize: Long,
        files: List<TorrentFileData>,
        seeds: Int,
        peers: Int
    ): EngineEvent = EngineEvent.MetadataReceived(
        infoHash = infoHash,
        name = name,
        totalSize = totalSize,
        files = files,
        seeds = seeds,
        peers = peers
    )

    fun torrentFinished(infoHash: String): EngineEvent =
        EngineEvent.TorrentFinished(infoHash)

    fun stateChanged(
        infoHash: String,
        state: String,
        prevState: String
    ): EngineEvent = EngineEvent.StateChanged(infoHash, state, prevState)

    fun saveResumeData(
        infoHash: String,
        resumeBytes: ByteArray?,
        torrentBytes: ByteArray?
    ): EngineEvent = EngineEvent.SaveResumeData(infoHash, resumeBytes, torrentBytes)

    fun saveResumeDataFailed(
        infoHash: String?,
        errorMessage: String
    ): EngineEvent = EngineEvent.SaveResumeDataFailed(infoHash, errorMessage)

    fun torrentError(
        infoHash: String,
        errorMessage: String,
        filename: String
    ): EngineEvent = EngineEvent.TorrentError(infoHash, errorMessage, filename)
}
