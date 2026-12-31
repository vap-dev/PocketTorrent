package com.vap.pockettorrent.p2p

import com.vap.pockettorrent.p2p.model.PauseReason

/**
 * Правила смены причин паузы. USER защищён от политик; политики не снимают
 * USER; ручной resume может снять USER или SEEDING_STOP, но не policy-паузу.
 */
internal object PauseReasonRules {

    fun canPauseByPolicy(
        active: Boolean,
        finished: Boolean,
        seeding: Boolean,
        existing: PauseReason?,
        requested: PauseReason
    ): Boolean {
        if (!active) return false
        if (finished && !seeding) return false
        if (existing == null) return true

        // Активный handle с оставшимся SEEDING_STOP — stale-состояние.
        // Политика или ручная пауза могут заменить его.
        if (existing == PauseReason.SEEDING_STOP) return true

        return requested == PauseReason.USER && existing == PauseReason.USER
    }

    fun canResume(current: PauseReason?, expected: PauseReason): Boolean {
        if (current == expected) return true
        // Ручной resume (USER) снимает и stale-паузу с неизвестной причиной
        // (например, после force-stop/restart), но не policy-паузу.
        return expected == PauseReason.USER &&
            (current == PauseReason.SEEDING_STOP || current == null)
    }

    /**
     * «Выход» должен оставить на паузе только активные задачи. Завершённые
     * без раздачи и уже приостановленные политикой не перезаписываются.
     */
    fun shouldPauseOnExit(
        paused: Boolean,
        finished: Boolean,
        seeding: Boolean,
        existing: PauseReason?
    ): Boolean {
        if (paused) return false
        return canPauseByPolicy(
            active = true,
            finished = finished,
            seeding = seeding,
            existing = existing,
            requested = PauseReason.USER
        )
    }
}
