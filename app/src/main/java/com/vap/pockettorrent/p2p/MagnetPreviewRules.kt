package com.vap.pockettorrent.p2p

/**
 * Правила magnet-предпросмотра.
 *
 * Добавлять magnet с флагом PAUSED нельзя: libtorrent в этом состоянии не
 * подключается ни к трекеру, ни к пирам, поэтому метаданные никогда не
 * придут. Предпросмотр использует UPLOAD_MODE (только метаданные), после
 * получения метаданных торрент ставится на паузу до подтверждения.
 */
object MagnetPreviewRules {

    fun useUploadMode(requestedPaused: Boolean): Boolean = requestedPaused

    /**
     * Предпросмотр не должен попадать в авто-очередь active_downloads:
     * иначе при заполненной очереди метаданные не запросятся.
     */
    fun previewDetachesAutoManaged(): Boolean = true

    fun shouldPauseAfterMetadata(currentPreviewHash: String?, metadataHash: String): Boolean =
        currentPreviewHash != null && currentPreviewHash == metadataHash
}
