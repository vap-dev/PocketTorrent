package com.vap.pockettorrent.p2p

import com.vap.pockettorrent.p2p.model.PauseReason

internal enum class SeedingStopAction {
    PAUSE,
    CLEAR_STALE_REASON,
    NONE
}

/**
 * Решение об автоостановке раздачи. Вынесено из TorrentEngine, чтобы
 * восстановление после перезапуска, TorrentFinished и stats-loop
 * использовали одно правило и его можно было проверить JVM-тестами.
 */
internal object SeedingStopRules {

    fun decide(
        paused: Boolean,
        finished: Boolean,
        seeding: Boolean,
        autoStopSeeding: Boolean,
        ratio: Double,
        ratioLimit: Double,
        currentReason: PauseReason?,
        autoStopSuppressed: Boolean
    ): SeedingStopAction {
        if (paused) return SeedingStopAction.NONE

        val shouldStop = !autoStopSuppressed && (
            (autoStopSeeding && finished && seeding) ||
                (ratioLimit > 0.0 && seeding && ratio >= ratioLimit)
            )

        return when {
            shouldStop &&
                (currentReason == null || currentReason == PauseReason.SEEDING_STOP) ->
                SeedingStopAction.PAUSE

            !shouldStop && currentReason == PauseReason.SEEDING_STOP ->
                SeedingStopAction.CLEAR_STALE_REASON

            else -> SeedingStopAction.NONE
        }
    }
}
