package com.vap.pockettorrent.ui.detail

import com.vap.pockettorrent.p2p.model.FilePriorityUi
import com.vap.pockettorrent.p2p.model.FileStateUi
import com.vap.pockettorrent.p2p.model.TorrentDetailUi
import com.vap.pockettorrent.p2p.model.TorrentUiStatus
import com.vap.pockettorrent.p2p.model.TrackerStatusUi
import java.net.URI

sealed interface OpenAction {
    data class OpenFile(val fileIndex: Int) : OpenAction
    data class Choose(val fileIndices: List<Int>) : OpenAction
    data object Disabled : OpenAction
}

data class OpenDecision(
    val action: OpenAction,
    val hint: String? = null
) {
    val enabled: Boolean get() = action !is OpenAction.Disabled
}

/**
 * Чистые правила экрана «Детали раздачи» (SPEC.md 2.4).
 *
 * «Открыть» не должен предлагать незавершённый файл. Для завершённой раздачи
 * с одним файлом открывается сам файл, для нескольких — выбор файла/папки.
 */
object DetailRules {

    const val FILE_NOT_READY_HINT = "Файл ещё не скачан"
    const val NO_DETAIL_HINT = "Данные о раздаче ещё не загружены"

    fun openDecision(detail: TorrentDetailUi?): OpenDecision {
        if (detail == null) {
            return OpenDecision(OpenAction.Disabled, NO_DETAIL_HINT)
        }

        val completedFiles = detail.files
            .filter { it.openable && it.isComplete() }
            .map { it.index }

        if (detail.isCompleted()) {
            val singleFile = detail.files.size == 1 && completedFiles.size == 1
            return if (singleFile) {
                OpenDecision(OpenAction.OpenFile(completedFiles.single()))
            } else {
                // Даже если завершённых файлов нет, папку открыть можно.
                OpenDecision(OpenAction.Choose(completedFiles))
            }
        }

        return when {
            completedFiles.isEmpty() ->
                OpenDecision(OpenAction.Disabled, FILE_NOT_READY_HINT)

            completedFiles.size == 1 ->
                OpenDecision(OpenAction.OpenFile(completedFiles.single()))

            else -> OpenDecision(OpenAction.Choose(completedFiles))
        }
    }

    fun TorrentDetailUi.isCompleted(): Boolean =
        state.progress >= 1f ||
            state.status == TorrentUiStatus.COMPLETED ||
            state.status == TorrentUiStatus.SEEDING

    fun FileStateUi.isComplete(): Boolean =
        size == 0L || progress >= 1f || (size > 0L && downloadedBytes >= size)

    fun isValidTrackerUrl(value: String): Boolean {
        val uri = runCatching { URI(value.trim()) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme !in setOf("udp", "http", "https")) return false
        if (uri.host.isNullOrBlank()) return false
        if (scheme == "udp" && uri.port <= 0) return false
        return true
    }

    /** libtorrent возвращает -1, когда общее число сидов/пиров неизвестно. */
    fun connectedTotalText(connected: Int, total: Int): String =
        if (total < 0) "$connected (—)" else "$connected ($total)"

    fun priorityLabel(priority: FilePriorityUi): String = when (priority) {
        FilePriorityUi.SKIP -> "Пропустить"
        FilePriorityUi.NORMAL -> "Обычный"
        FilePriorityUi.HIGH -> "Высокий"
    }

    fun trackerStatusLabel(status: TrackerStatusUi): String = when (status) {
        TrackerStatusUi.WORKING -> "Работает"
        TrackerStatusUi.UPDATING -> "Обновляется"
        TrackerStatusUi.NOT_WORKING -> "Не работает"
        TrackerStatusUi.UNKNOWN -> "Неизвестно"
    }
}
