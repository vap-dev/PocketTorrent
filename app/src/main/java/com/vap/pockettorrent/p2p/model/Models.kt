package com.vap.pockettorrent.p2p.model

enum class TorrentUiStatus {
    DOWNLOADING,
    SEEDING,
    PAUSED,
    WAITING_WIFI,
    WAITING_BATTERY,
    CHECKING,
    COMPLETED,
    ERROR
}

enum class PauseReason {
    USER,
    WIFI_POLICY,
    BATTERY_POLICY,
    SEEDING_STOP
}

enum class FilePriorityUi {
    SKIP,
    NORMAL,
    HIGH
}

data class TorrentStateUi(
    val infoHash: String,
    val name: String,
    val status: TorrentUiStatus,
    val pauseReason: PauseReason? = null,
    val progress: Float,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val downloadRate: Long,
    val uploadRate: Long,
    val etaSeconds: Long,
    val peers: Int,
    val seeds: Int,
    val ratio: Double,
    val savePath: String,
    val addedAt: Long,
    val completedAt: Long? = null
)

data class SessionStatsUi(
    val downloadRate: Long = 0,
    val uploadRate: Long = 0,
    val activeCount: Int = 0,
    val totalCount: Int = 0
)

sealed interface PreviewState {
    data object Idle : PreviewState
    data object LoadingMetadata : PreviewState
    data class Ready(
        val infoHash: String,
        val name: String,
        val totalSize: Long,
        val files: List<PreviewFile>,
        val seeds: Int,
        val peers: Int,
        val freeSpaceBytes: Long,
        val savePath: String
    ) : PreviewState
    data class Error(
        val message: String,
        val retryable: Boolean
    ) : PreviewState
}

data class PreviewFile(
    val index: Int,
    val path: String,
    val size: Long,
    val selected: Boolean = true,
    val priority: FilePriorityUi = FilePriorityUi.NORMAL
)

data class FileStateUi(
    val index: Int,
    val path: String,
    val size: Long,
    val downloadedBytes: Long,
    val progress: Float,
    val priority: FilePriorityUi,
    val openable: Boolean
)

data class TrackerUi(
    val url: String,
    val status: TrackerStatusUi,
    val message: String? = null,
    val peers: Int = 0
)

enum class TrackerStatusUi {
    WORKING,
    UPDATING,
    NOT_WORKING,
    UNKNOWN
}

data class PeerUi(
    val endpoint: String,
    val client: String,
    val downloadRate: Long,
    val uploadRate: Long,
    val progress: Float,
    val flags: String
)

data class TorrentDetailUi(
    val state: TorrentStateUi,
    val infoHash: String,
    val savePath: String,
    val totalTimeMs: Long,
    val ratio: Double,
    val seedsConnected: Int,
    val seedsTotal: Int,
    val peersConnected: Int,
    val peersTotal: Int,
    val files: List<FileStateUi>,
    val trackers: List<TrackerUi>,
    val peersList: List<PeerUi>
)
