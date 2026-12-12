package com.exodidio.tune.ui.navigation

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.exodidio.tune.player.FunFeaturesSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtworkCardInspectTest {
    @Test
    fun funFeaturesDefaults_cardInspectIsDisabledByDefault() {
        val defaults = FunFeaturesSettings()
        assertFalse(defaults.cardInspectPreview)
    }

    @Test
    fun computeInspectTiltFromDrag_isZeroAtOriginAndBoundedForExtremeDrag() {
        val zero = computeInspectTiltFromDrag(0f, 0f, cardSizePx = 800f)
        assertEquals(0f, zero.x, 0.0001f)
        assertEquals(0f, zero.y, 0.0001f)

        val positive = computeInspectTiltFromDrag(250f, -150f, cardSizePx = 800f)
        assertTrue(positive.x in 0.3f..0.95f)
        assertTrue(positive.y in -0.8f..-0.2f)

        val extreme = computeInspectTiltFromDrag(50_000f, -50_000f, cardSizePx = 800f)
        assertTrue(extreme.x in 0.99f..1.0f)
        assertTrue(extreme.y in -1.0f..-0.99f)
    }

    @Test
    fun inspectTiltAngles_mapsDragDirectionAndRespectsReduceMotion() {
        val normal = inspectTiltAngles(tiltX = 0.5f, tiltY = -0.5f, reduceMotion = false)
        assertEquals(8f, normal.rotationX, 0.001f)
        assertEquals(8f, normal.rotationY, 0.001f)
        assertEquals(1f, normal.rotationZ, 0.001f)

        val reduced = inspectTiltAngles(tiltX = 1f, tiltY = -1f, reduceMotion = true)
        assertEquals(4f, reduced.rotationX, 0.001f)
        assertEquals(4f, reduced.rotationY, 0.001f)
        assertEquals(0f, reduced.rotationZ, 0.001f)
    }

    @Test
    fun inspectCardTargetBounds_centersSquareCardInsideViewportAndPreventsClip() {
        val portrait = inspectCardTargetBounds(viewportWidth = 400f, viewportHeight = 720f)
        assertEquals(portrait.width, portrait.height, 0.01f)
        assertEquals(400f * 0.72f, portrait.width, 0.01f)
        assertEquals(200f, portrait.center.x, 0.01f)
        assertTrue(portrait.top >= 0f && portrait.bottom <= 720f)

        val landscape = inspectCardTargetBounds(viewportWidth = 1200f, viewportHeight = 720f)
        assertEquals(landscape.width, landscape.height, 0.01f)
        assertEquals(720f * 0.50f, landscape.width, 0.01f)
        assertEquals(600f, landscape.center.x, 0.01f)
        assertTrue(landscape.top >= 0f && landscape.bottom <= 720f)

        // Scrim stays flush near its surface while the card rises well above any lifted buttons.
        assertTrue(CardInspectScrimZ.value <= 4f)
        val mainHalfDiag = kotlin.math.hypot(landscape.width * 0.5f, landscape.height * 0.5f)
        val mainBackDrop = mainHalfDiag * kotlin.math.sin(Math.toRadians(16.0)).toFloat()
        assertTrue(CardInspectLiftZ.value - mainBackDrop > 60f)
    }

    @Test
    fun cardInspectHostState_respectsEnabledFlagAndOwnerLifecycle() {
        val host = CardInspectHostState()
        val ownerA = Any()
        val ownerB = Any()
        val rect = Rect(100f, 200f, 400f, 500f)

        // Disabled by default: startInspect must be a no-op
        host.startInspect(ownerA, rect, 12.dp, Color.Red) {}
        assertFalse(host.active)
        assertNull(host.content)

        // Enable and start
        host.enabled = true
        host.startInspect(ownerA, rect, 12.dp, Color.Red) {}
        assertTrue(host.active)
        assertNotNull(host.content)
        assertEquals(ownerA, host.activeOwnerId)

        // Only active owner updates drag
        host.updateDrag(ownerB, Offset(50f, 50f))
        assertEquals(Offset.Zero, host.dragDelta)
        host.updateDrag(ownerA, Offset(32f, -18f))
        assertEquals(Offset(32f, -18f), host.dragDelta)

        // Ending inspection clears active & dragDelta, keeps content until settled
        host.endInspect(ownerA)
        assertFalse(host.active)
        assertEquals(Offset.Zero, host.dragDelta)
        host.liftProgress = 0f
        host.onOverlaySettled()
        assertNull(host.content)
        assertNull(host.activeOwnerId)

        // dismissIfOwner only clears matching owner
        host.startInspect(ownerA, rect, 12.dp, Color.Blue) {}
        host.dismissIfOwner(ownerB)
        assertTrue(host.active)
        host.dismissIfOwner(ownerA)
        assertFalse(host.active)
        assertNull(host.content)
    }

    @Test
    fun spatialInspectRotation3D_combinesAxesAndReturnsIdentityAtZero() {
        val zero = spatialInspectRotation3D(0f, 0f)
        assertEquals(0f, zero.degree, 0.001f)

        val right = spatialInspectRotation3D(rxDeg = 0f, ryDeg = 18f)
        assertEquals(18f, right.degree, 0.001f)
        assertEquals(0f, right.axis.x, 0.001f)
        assertEquals(1f, right.axis.y, 0.001f)
        assertEquals(0f, right.axis.z, 0.001f)

        val diagonal = spatialInspectRotation3D(rxDeg = 3f, ryDeg = 4f)
        assertEquals(5f, diagonal.degree, 0.001f)
        assertEquals(0.6f, diagonal.axis.x, 0.001f)
        assertEquals(0.8f, diagonal.axis.y, 0.001f)
    }
}
