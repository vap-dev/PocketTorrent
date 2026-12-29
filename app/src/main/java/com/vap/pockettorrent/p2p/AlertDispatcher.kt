package com.vap.pockettorrent.p2p

import org.libtorrent4j.AlertListener
import org.libtorrent4j.AddTorrentParams
import org.libtorrent4j.ErrorCode
import org.libtorrent4j.TorrentHandle
import org.libtorrent4j.TorrentStatus
import org.libtorrent4j.alerts.AddTorrentAlert
import org.libtorrent4j.alerts.Alert
import org.libtorrent4j.alerts.AlertType
import org.libtorrent4j.alerts.MetadataReceivedAlert
import org.libtorrent4j.alerts.SaveResumeDataAlert
import org.libtorrent4j.alerts.SaveResumeDataFailedAlert
import org.libtorrent4j.alerts.StateChangedAlert
import org.libtorrent4j.alerts.TorrentErrorAlert
import org.libtorrent4j.alerts.TorrentFinishedAlert

/** События libtorrent, которые использует движок. */
sealed interface EngineEvent {
    data class AddTorrent(
        val params: AddTorrentParams,
        val error: ErrorCode
    ) : EngineEvent

    data class MetadataReceived(val handle: TorrentHandle) : EngineEvent

    data class TorrentFinished(val handle: TorrentHandle) : EngineEvent

    data class StateChanged(
        val handle: TorrentHandle,
        val state: TorrentStatus.State,
        val prevState: TorrentStatus.State
    ) : EngineEvent

    data class SaveResumeData(val params: AddTorrentParams) : EngineEvent

    data class SaveResumeDataFailed(
        val handle: TorrentHandle,
        val error: ErrorCode
    ) : EngineEvent

    data class TorrentError(
        val handle: TorrentHandle,
        val error: ErrorCode,
        val filename: String
    ) : EngineEvent
}

/**
 * AlertListener, который фильтрует нужные типы алертов и передаёт их в движок
 * в виде [EngineEvent].
 *
 * Callback вызывается из потока libtorrent, поэтому [onEvent] не должен
 * выполнять блокирующие операции: движок только складывает событие в канал.
 */
class AlertDispatcher(
    private val onEvent: (EngineEvent) -> Unit
) : AlertListener {

    override fun types(): IntArray = TYPES

    override fun alert(alert: Alert<*>) {
        val event: EngineEvent = when (alert) {
            is AddTorrentAlert -> EngineEvent.AddTorrent(alert.params(), alert.error())
            is MetadataReceivedAlert -> EngineEvent.MetadataReceived(alert.handle())
            is TorrentFinishedAlert -> EngineEvent.TorrentFinished(alert.handle())
            is StateChangedAlert -> EngineEvent.StateChanged(
                handle = alert.handle(),
                state = alert.state,
                prevState = alert.prevState
            )
            is SaveResumeDataAlert -> EngineEvent.SaveResumeData(alert.params())
            is SaveResumeDataFailedAlert -> EngineEvent.SaveResumeDataFailed(
                handle = alert.handle(),
                error = alert.error()
            )
            is TorrentErrorAlert -> EngineEvent.TorrentError(
                handle = alert.handle(),
                error = alert.error(),
                filename = alert.filename()
            )
            else -> return
        }
        onEvent(event)
    }

    private companion object {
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
