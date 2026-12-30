package com.vap.pockettorrent.p2p

import com.vap.pockettorrent.p2p.model.TorrentStateUi

/**
 * Торрент, открытый в предпросмотре, не должен попадать в список загрузок и,
 * следовательно, синхронизироваться в Room до подтверждения.
 */
internal object TorrentVisibility {
    fun visible(
        torrents: List<TorrentStateUi>,
        currentPreviewHash: String?
    ): List<TorrentStateUi> {
        if (currentPreviewHash == null) return torrents
        return torrents.filterNot { it.infoHash == currentPreviewHash }
    }
}
