package com.vap.pockettorrent.p2p

import android.util.Log
import org.libtorrent4j.AddTorrentParams
import org.libtorrent4j.AlertListener
import org.libtorrent4j.Vectors
import org.libtorrent4j.alerts.AddTorrentAlert
import org.libtorrent4j.alerts.Alert
import org.libtorrent4j.alerts.AlertType
import org.libtorrent4j.alerts.MetadataReceivedAlert
import org.libtorrent4j.alerts.SaveResumeDataAlert
import org.libtorrent4j.alerts.SaveResumeDataFailedAlert
import org.libtorrent4j.alerts.StateChangedAlert
import org.libtorrent4j.alerts.TorrentErrorAlert
import org.libtorrent4j.alerts.TorrentFinishedAlert
import org.libtorrent4j.swig.libtorrent

/**
 * AlertListener, который фильтрует нужные типы алертов и передаёт их в движок
 * в виде [EngineEvent].
 *
 * Callback вызывается из потока libtorrent и после возврата освобождает
 * SWIG-объекты alert'а. Поэтому все нужные данные извлекаются здесь же,
 * внутри callback, а в канал попадают только JVM-снимки. Блокирующего IO в
 * callback нет: запись resume на диск выполняет корутина движка.
 */
class AlertDispatcher(
    private val onEvent: (EngineEvent) -> Unit
) : AlertListener {

    override fun types(): IntArray = TYPES

    override fun alert(alert: Alert<*>) {
        val event = try {
            map(alert)
        } catch (t: Throwable) {
            Log.e(TAG, "Не удалось извлечь данные alert ${alert.type()}", t)
            null
        }
        if (event != null) onEvent(event)
    }

    private fun map(alert: Alert<*>): EngineEvent? {
        return when (alert) {
            is AddTorrentAlert -> {
                val error = alert.error()
                EngineEventFactory.addTorrent(
                    infoHash = hashOf(alert.params()),
                    errorMessage = error.message,
                    isError = error.isError
                )
            }

            is MetadataReceivedAlert -> {
                val handle = alert.handle()
                if (!handle.isValid()) return null
                val infoHash = handle.infoHash().toHex()
                val info = runCatching { handle.torrentFile() }.getOrNull()
                val files = info?.files()?.let { fs ->
                    (0 until fs.numFiles()).map { index ->
                        TorrentFileData(
                            index = index,
                            path = fs.filePath(index),
                            size = fs.fileSize(index)
                        )
                    }
                } ?: emptyList()
                val status = runCatching { handle.status() }.getOrNull()
                EngineEventFactory.metadataReceived(
                    infoHash = infoHash,
                    name = info?.name().orEmpty(),
                    totalSize = info?.totalSize() ?: 0L,
                    files = files,
                    seeds = status?.numSeeds() ?: 0,
                    peers = status?.numPeers() ?: 0
                )
            }

            is TorrentFinishedAlert -> {
                val handle = alert.handle()
                if (!handle.isValid()) return null
                EngineEventFactory.torrentFinished(handle.infoHash().toHex())
            }

            is StateChangedAlert -> {
                val handle = alert.handle()
                if (!handle.isValid()) return null
                EngineEventFactory.stateChanged(
                    infoHash = handle.infoHash().toHex(),
                    state = alert.state.name,
                    prevState = alert.prevState.name
                )
            }

            is SaveResumeDataAlert -> {
                val params = alert.params()
                val infoHash = hashOf(params) ?: return null
                val resumeBytes = runCatching { AddTorrentParams.writeResumeDataBuf(params) }
                    .getOrElse { t ->
                        Log.w(TAG, "Не удалось извлечь resume-data для $infoHash", t)
                        null
                    }
                // SAVE_INFO_DICT заполняет torrentInfo только при наличии метаданных.
                // Без info не пытаемся генерировать .torrent — иначе libtorrent
                // бросает "missing or invalid 'info' section".
                val hasInfo = runCatching { params.torrentInfo != null }.getOrDefault(false)
                val torrentBytes = if (!hasInfo) {
                    null
                } else {
                    runCatching {
                        Vectors.byte_vector2bytes(
                            libtorrent.write_torrent_file_buf_ex(params.swig())
                        )
                    }.getOrElse { t ->
                        Log.w(TAG, "Не удалось извлечь .torrent для $infoHash", t)
                        null
                    }
                }
                EngineEventFactory.saveResumeData(
                    infoHash = infoHash,
                    resumeBytes = resumeBytes,
                    torrentBytes = torrentBytes
                )
            }

            is SaveResumeDataFailedAlert -> {
                val handle = alert.handle()
                val infoHash = if (handle.isValid()) handle.infoHash().toHex() else null
                EngineEventFactory.saveResumeDataFailed(
                    infoHash = infoHash,
                    errorMessage = alert.error().message
                )
            }

            is TorrentErrorAlert -> {
                val handle = alert.handle()
                if (!handle.isValid()) return null
                EngineEventFactory.torrentError(
                    infoHash = handle.infoHash().toHex(),
                    errorMessage = alert.error().message,
                    filename = alert.filename()
                )
            }

            else -> null
        }
    }

    private fun hashOf(params: AddTorrentParams): String? = runCatching {
        val infoHashes = params.infoHashes
        (infoHashes.best ?: infoHashes.v1)?.toHex()
    }.getOrNull() ?: runCatching {
        params.torrentInfo?.infoHash()?.toHex()
    }.getOrNull()

    private companion object {
        const val TAG = "PocketTorrent"

        val TRACKED: Set<AlertType> = setOf(
            AlertType.ADD_TORRENT,
            AlertType.METADATA_RECEIVED,
            AlertType.TORRENT_FINISHED,
            AlertType.STATE_CHANGED,
            AlertType.SAVE_RESUME_DATA,
            AlertType.SAVE_RESUME_DATA_FAILED,
            AlertType.TORRENT_ERROR
        )

        val TYPES: IntArray = TRACKED.map { it.swig() }.toIntArray()
    }
}
