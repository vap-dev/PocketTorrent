package com.vap.pockettorrent.ui.detail

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.vap.pockettorrent.App
import com.vap.pockettorrent.p2p.TorrentEngineApi
import com.vap.pockettorrent.p2p.model.FilePriorityUi
import com.vap.pockettorrent.p2p.model.PauseReason
import com.vap.pockettorrent.p2p.model.TorrentDetailUi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** CONTRACTS.md 13.3. */
data class DetailUiState(
    val tab: DetailTab = DetailTab.OVERVIEW,
    val detail: TorrentDetailUi? = null,
    val isLoading: Boolean = false,
    val error: String? = null
)

enum class DetailTab { OVERVIEW, FILES, TRACKERS }

sealed interface DetailEvent {
    data class SelectTab(val tab: DetailTab) : DetailEvent
    data object CopyHash : DetailEvent
    data object Resume : DetailEvent
    data object Recheck : DetailEvent
    data class SetFilePriority(
        val fileIndex: Int,
        val priority: FilePriorityUi
    ) : DetailEvent
    data class AddTracker(val url: String) : DetailEvent
    data class Delete(val deleteFiles: Boolean) : DetailEvent
}

sealed interface DetailEffect {
    data class CopyText(val text: String) : DetailEffect
    data class Message(val text: String) : DetailEffect
    data object Close : DetailEffect
}

/**
 * Экран «Детали раздачи» (SPEC.md 2.4, CONTRACTS.md 13.3).
 *
 * Зависимости переданы явно, чтобы правила экрана проверялись unit-тестами
 * без Android-контекста. Ручной resume всегда передаёт [PauseReason.USER]
 * явным аргументом — UI не должен полагаться на значение по умолчанию.
 */
class DetailViewModel(
    private val infoHash: String,
    private val engine: TorrentEngineApi,
    private val deleteFromStore: suspend (String) -> Unit = {}
) : ViewModel() {

    private val _uiState = MutableStateFlow(DetailUiState(isLoading = true))
    val uiState: StateFlow<DetailUiState> = _uiState.asStateFlow()

    private val _effects = Channel<DetailEffect>(Channel.BUFFERED)
    val effects: Flow<DetailEffect> = _effects.receiveAsFlow()

    init {
        viewModelScope.launch {
            engine.observeDetail(infoHash)
                .onEach { detail ->
                    _uiState.update {
                        it.copy(detail = detail, isLoading = false, error = null)
                    }
                }
                .catch {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = "Не удалось загрузить детали раздачи"
                        )
                    }
                }
                .collect {}

            _uiState.update { state ->
                if (state.detail == null && state.error == null) {
                    state.copy(
                        isLoading = false,
                        error = "Раздача не найдена"
                    )
                } else {
                    state
                }
            }
        }
    }

    fun onEvent(event: DetailEvent) {
        when (event) {
            is DetailEvent.SelectTab ->
                _uiState.update { it.copy(tab = event.tab) }

            DetailEvent.CopyHash -> {
                val hash = _uiState.value.detail?.infoHash
                if (!hash.isNullOrBlank()) {
                    _effects.trySend(DetailEffect.CopyText(hash))
                }
            }

            DetailEvent.Resume -> {
                engine.start()
                engine.resumeTorrent(infoHash, PauseReason.USER)
            }

            DetailEvent.Recheck -> engine.forceRecheck(infoHash)

            is DetailEvent.SetFilePriority ->
                engine.setFilePriority(
                    infoHash,
                    event.fileIndex,
                    event.priority
                )

            is DetailEvent.AddTracker -> {
                val url = event.url.trim()
                if (!DetailRules.isValidTrackerUrl(url)) {
                    _effects.trySend(
                        DetailEffect.Message("Некорректный адрес трекера")
                    )
                } else {
                    engine.addTracker(infoHash, url)
                }
            }

            is DetailEvent.Delete -> {
                viewModelScope.launch {
                    engine.removeTorrent(infoHash, event.deleteFiles)
                    runCatching { deleteFromStore(infoHash) }
                    _effects.send(DetailEffect.Close)
                }
            }
        }
    }

    /** Возвращает URI файла только для завершённого и доступного файла. */
    fun openFile(fileIndex: Int): Uri {
        val file = _uiState.value.detail?.files?.firstOrNull {
            it.index == fileIndex
        } ?: return Uri.EMPTY
        if (!file.openable || !DetailRules.run { file.isComplete() }) {
            return Uri.EMPTY
        }
        return engine.openFile(infoHash, fileIndex)
    }

    companion object {
        fun factory(infoHash: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[
                    ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY
                ] as App
                DetailViewModel(
                    infoHash = infoHash,
                    engine = app.container.torrentEngine,
                    deleteFromStore = { hash ->
                        app.container.torrentRepository.delete(hash)
                    }
                )
            }
        }
    }
}
