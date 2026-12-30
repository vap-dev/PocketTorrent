package com.vap.pockettorrent.p2p

import com.vap.pockettorrent.p2p.model.PauseReason

/**
 * Правило управления флагом `AUTO_MANAGED` (авто-очередь libtorrent).
 *
 * Приложение само управляет паузой/возобновлением через [PauseReason], но
 * лимиты очереди (`active_downloads` / `active_seeds`) отдаёт авто-менеджеру
 * libtorrent. Авто-менеджер возобновляет любую приостановленную раздачу с
 * флагом `AUTO_MANAGED`, поэтому пауза, выставленная приложением, обязана
 * снимать этот флаг, а возобновление/активация — возвращать его. Иначе
 * ручная пауза (USER) и policy-паузы снимаются авто-менеджером через ~15 с.
 */
internal object AutoManagedRules {

    /**
     * Пауза по любой причине (USER / WIFI_POLICY / BATTERY_POLICY /
     * SEEDING_STOP) должна выводить раздачу из авто-очереди.
     */
    fun clearOnPause(reason: PauseReason): Boolean = true

    /**
     * Возобновление/активация возвращает раздачу в авто-очередь, чтобы
     * лимиты active_downloads/active_seeds снова применялись.
     */
    fun restoreOnResume(): Boolean = true
}
