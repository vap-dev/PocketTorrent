package com.vap.pockettorrent.ui.format

import com.vap.pockettorrent.p2p.model.PauseReason
import com.vap.pockettorrent.p2p.model.TorrentUiStatus

/**
 * Единые тексты статусов и причин паузы для всех экранов.
 *
 * Статус SEEDING всегда называется «Раздача» (SPEC.md 2.3).
 * Причина паузы может отсутствовать: null означает, что пауза не выставлена
 * пользователем или политикой, и это не должно трактоваться как ошибка.
 */
object TorrentStatusText {

    fun statusLabel(status: TorrentUiStatus): String = when (status) {
        TorrentUiStatus.DOWNLOADING -> "Загрузка"
        TorrentUiStatus.SEEDING -> "Раздача"
        TorrentUiStatus.PAUSED -> "Пауза"
        TorrentUiStatus.WAITING_WIFI -> "Ожидание Wi-Fi"
        TorrentUiStatus.WAITING_BATTERY -> "Ожидание зарядки"
        TorrentUiStatus.CHECKING -> "Проверка"
        TorrentUiStatus.COMPLETED -> "Завершено"
        TorrentUiStatus.ERROR -> "Ошибка"
    }

    fun pauseReasonLabel(reason: PauseReason?): String = when (reason) {
        null -> "—"
        PauseReason.USER -> "Пауза пользователя"
        PauseReason.WIFI_POLICY -> "Политика Wi-Fi"
        PauseReason.BATTERY_POLICY -> "Политика батареи"
        PauseReason.SEEDING_STOP -> "Автостоп раздачи"
    }
}
