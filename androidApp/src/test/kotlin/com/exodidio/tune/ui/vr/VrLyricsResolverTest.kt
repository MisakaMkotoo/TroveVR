package com.exodidio.tune.ui.vr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VrLyricsResolverTest {
    @Test
    fun distantStageTriplesDistanceAndCoverSize() {
        assertEquals(25.5f, VrStageDistanceMeters, 0.001f)
        assertEquals(10.8f, VrCoverWorldSizeMeters, 0.001f)
    }

    @Test
    fun computeVrLyricsAttachmentScaleMatchesCoverHeight() {
        val baseHeightMeters = 0.75f
        val scale = computeVrLyricsAttachmentScale(baseHeightMeters)
        assertEquals(VrCoverWorldSizeMeters, scale * baseHeightMeters, 0.001f)
        assertTrue(computeVrLyricsAttachmentScale(0f) <= 36f)
    }
}
