package com.vap.pockettorrent.p2p

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MagnetPreviewRulesTest {

    @Test
    fun previewMagnetUsesUploadModeInsteadOfPausedFlag() {
        assertTrue(MagnetPreviewRules.useUploadMode(requestedPaused = true))
        assertFalse(MagnetPreviewRules.useUploadMode(requestedPaused = false))
    }

    @Test
    fun previewMagnetIsDetachedFromAutoManagedQueue() {
        assertTrue(MagnetPreviewRules.previewDetachesAutoManaged())
    }

    @Test
    fun onlyCurrentPreviewIsPausedWhenItsMetadataArrives() {
        assertTrue(
            MagnetPreviewRules.shouldPauseAfterMetadata(
                currentPreviewHash = "abc",
                metadataHash = "abc"
            )
        )
        assertFalse(
            MagnetPreviewRules.shouldPauseAfterMetadata(
                currentPreviewHash = null,
                metadataHash = "abc"
            )
        )
        assertFalse(
            MagnetPreviewRules.shouldPauseAfterMetadata(
                currentPreviewHash = "abc",
                metadataHash = "def"
            )
        )
    }
}
