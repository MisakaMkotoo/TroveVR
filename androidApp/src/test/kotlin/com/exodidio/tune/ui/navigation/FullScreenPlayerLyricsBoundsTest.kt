package com.exodidio.tune.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FullScreenPlayerLyricsBoundsTest {
    @Test
    fun `rows scrolled completely above viewport cannot intercept top ui or artwork taps`() {
        assertFalse(
            isLyricRowClickableWithinViewport(
                rowTopY = -120f,
                rowHeightPx = 80,
                viewportHeightPx = 900,
                bottomInsetPx = 220f,
            ),
        )
        assertFalse(
            isLyricRowClickableWithinViewport(
                rowTopY = -80f,
                rowHeightPx = 80,
                viewportHeightPx = 900,
                bottomInsetPx = 220f,
            ),
        )
    }

    @Test
    fun `rows intersecting visible cutoff range remain clickable`() {
        assertTrue(
            isLyricRowClickableWithinViewport(
                rowTopY = -20f,
                rowHeightPx = 80,
                viewportHeightPx = 900,
                bottomInsetPx = 220f,
            ),
        )
        assertTrue(
            isLyricRowClickableWithinViewport(
                rowTopY = 160f,
                rowHeightPx = 80,
                viewportHeightPx = 900,
                bottomInsetPx = 220f,
            ),
        )
    }

    @Test
    fun `rows below bottom controls cutoff cannot be clicked`() {
        assertFalse(
            isLyricRowClickableWithinViewport(
                rowTopY = 680f,
                rowHeightPx = 80,
                viewportHeightPx = 900,
                bottomInsetPx = 220f,
            ),
        )
    }

    @Test
    fun `follow scroll and final screen y clamp to scroll bounds to avoid last frame snap`() {
        assertEquals(0f, clampedFollowTargetScroll(targetTopPx = 100f, focusScreenYPx = 300f, maxScrollPx = 1_200f), 0.001f)
        assertEquals(1_200f, clampedFollowTargetScroll(targetTopPx = 1_700f, focusScreenYPx = 300f, maxScrollPx = 1_200f), 0.001f)
        assertEquals(100f, clampedFollowFinalScreenY(rowTopPx = 100f, targetTopPx = 100f, focusScreenYPx = 300f, maxScrollPx = 1_200f), 0.001f)
        assertEquals(500f, clampedFollowFinalScreenY(rowTopPx = 1_700f, targetTopPx = 1_700f, focusScreenYPx = 300f, maxScrollPx = 1_200f), 0.001f)
    }

    @Test
    fun `follow transition stays active until visible residual converges`() {
        assertFalse(
            isLyricsFollowAnimationSettled(
                elapsedMs = 80f,
                anchorProgress = 1f,
                maxVisibleResidualPx = 0f,
            ),
        )
        assertFalse(
            isLyricsFollowAnimationSettled(
                elapsedMs = 2_400f,
                anchorProgress = 1f,
                maxVisibleResidualPx = 4.2f,
            ),
        )
        assertTrue(
            isLyricsFollowAnimationSettled(
                elapsedMs = 2_600f,
                anchorProgress = 0.9995f,
                maxVisibleResidualPx = 0.2f,
            ),
        )
        assertTrue(
            isLyricsFollowAnimationSettled(
                elapsedMs = 8_000f,
                anchorProgress = 0.5f,
                maxVisibleResidualPx = 50f,
            ),
        )
    }

    @Test
    fun `foreground return snaps immediately when pending or inside snap window`() {
        assertTrue(shouldSnapLyricsForForegroundReturn(hasPendingReturn = true, nowElapsedMs = 5_000L, snapWindowUntilMs = 0L))
        assertTrue(shouldSnapLyricsForForegroundReturn(hasPendingReturn = false, nowElapsedMs = 1_200L, snapWindowUntilMs = 1_450L))
        assertFalse(shouldSnapLyricsForForegroundReturn(hasPendingReturn = false, nowElapsedMs = 1_500L, snapWindowUntilMs = 1_450L))
    }

    @Test
    fun `lyricZOffsetDpForDistance keeps focused lyric at double hover height and decreases monotonically`() {
        val focused = lyricZOffsetDpForDistance(0)
        assertEquals(76f, focused, 0.001f)
        var previous = focused
        for (distance in 1..LyricTrailMaxRows) {
            val z = lyricZOffsetDpForDistance(distance)
            assertTrue("Expected distance $distance z ($z) < previous ($previous)", z < previous)
            previous = z
        }
        assertEquals(0f, lyricZOffsetDpForDistance(LyricTrailMaxRows))
        assertEquals(0f, lyricZOffsetDpForDistance(Int.MAX_VALUE))
    }

    @Test
    fun `wordKaraokeLiftFactor smoothly rises from zero to one`() {
        assertEquals(0f, wordKaraokeLiftFactor(positionMs = 999L, startMs = 1_000L, durationMs = 200L), 0.0001f)
        val mid = wordKaraokeLiftFactor(positionMs = 1_260L, startMs = 1_000L, durationMs = 200L)
        assertTrue(mid > 0f && mid < 1f)
        assertEquals(1f, wordKaraokeLiftFactor(positionMs = 1_600L, startMs = 1_000L, durationMs = 200L), 0.0001f)
    }

    @Test
    fun `synced lyric edge alpha hides rows past top and bottom cutoff while keeping focus bright`() {
        assertEquals(
            1f,
            computeSyncedLyricRowEdgeAlpha(
                rowTopY = 56f,
                rowHeightPx = 60,
                viewportHeightPx = 900,
                bottomInsetPx = 0f,
                edgeRangePx = 100f,
                isFocusedRow = true,
                focusRowTopMinPx = 30f,
            ),
            0.001f,
        )
        assertEquals(
            0f,
            computeSyncedLyricRowEdgeAlpha(
                rowTopY = -4f,
                rowHeightPx = 60,
                viewportHeightPx = 900,
                bottomInsetPx = 0f,
                edgeRangePx = 100f,
                isFocusedRow = false,
                focusRowTopMinPx = 30f,
            ),
            0.001f,
        )
        assertEquals(
            0f,
            computeSyncedLyricRowEdgeAlpha(
                rowTopY = 670f,
                rowHeightPx = 60,
                viewportHeightPx = 900,
                bottomInsetPx = 200f,
                edgeRangePx = 100f,
                isFocusedRow = false,
                focusRowTopMinPx = 30f,
            ),
            0.001f,
        )
    }
}
