package com.alforjadigital.ultimategallery.feature.photoedit

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StageViewportTest {
    // A 1000 x 800 stage with 10 px padding and a 2000 x 1000 photo: fitted at scale 0.49, 980 x 490, centered.
    private val frame = StageFrame(1000f, 800f, 2000, 1000, 10f)

    @Test
    fun fittedPhotoIsCenteredWithinThePadding() {
        val fit = StageViewport.FITTED.fit(frame)
        assertEquals(0.49f, fit.scale, 1e-4f)
        assertEquals(10f, fit.left, 1e-3f)
        assertEquals(155f, fit.top, 1e-3f)
        assertFalse(StageViewport.FITTED.isZoomed)
    }

    @Test
    fun pinchKeepsThePhotoPointUnderTheFingers() {
        val before = StageViewport.FITTED.fit(frame)
        val centroid = Offset(300f, 400f)
        val point = before.toPoint(centroid)
        val zoomed = StageViewport.FITTED.transformed(frame, centroid, Offset.Zero, 3f)
        assertEquals(3f, zoomed.zoom, 1e-4f)
        val after = zoomed.fit(frame).toPoint(centroid)
        assertEquals(point.x, after.x, 1e-4f)
        assertEquals(point.y, after.y, 1e-4f)
        assertTrue(zoomed.isZoomed)
    }

    @Test
    fun zoomStaysWithinLimits() {
        assertEquals(StageViewport.MIN_ZOOM, StageViewport.FITTED.transformed(frame, frame.center, Offset.Zero, 0.2f).zoom, 1e-4f)
        assertEquals(StageViewport.MAX_ZOOM, StageViewport.FITTED.transformed(frame, frame.center, Offset.Zero, 50f).zoom, 1e-4f)
    }

    @Test
    fun panIsBoundedSoThePhotoNeverLeavesTheStage() {
        val zoomed = StageViewport.FITTED.transformed(frame, frame.center, Offset(5000f, -5000f), 2f)
        val fit = zoomed.fit(frame)
        // At 2x the photo is 1960 x 980: its left edge stops at the padding and its bottom edge at the stage bottom minus it.
        assertEquals(10f, fit.left, 1e-3f)
        assertEquals(800f - 10f, fit.top + 1000 * fit.scale, 1e-3f)
    }

    @Test
    fun fittedPhotoCannotBePanned() {
        val moved = StageViewport.FITTED.transformed(frame, frame.center, Offset(200f, 200f), 1f)
        assertEquals(StageViewport.FITTED, moved)
    }

    @Test
    fun aSmallStageReclampsAnOldOffset() {
        val zoomed = StageViewport.FITTED.transformed(frame, frame.center, Offset(400f, 0f), 2f)
        val smaller = frame.copy(stageHeight = 400f)
        val fit = zoomed.fit(smaller)
        assertTrue(fit.left <= smaller.pad + 1e-3f)
        assertTrue(fit.left + 2000 * fit.scale >= smaller.stageWidth - smaller.pad - 1e-3f)
    }

    @Test
    fun zoomedToBringsThePointTowardsTheFingers() {
        val at = Offset(500f, 400f)
        val v = StageViewport.FITTED.zoomedTo(frame, at, StageViewport.DOUBLE_TAP_ZOOM)
        assertEquals(StageViewport.DOUBLE_TAP_ZOOM, v.zoom, 1e-4f)
        val p = v.fit(frame).toPoint(at)
        assertEquals(0.5f, p.x, 1e-4f)
        assertEquals(0.5f, p.y, 1e-4f)
    }

    @Test
    fun lerpRunsFromOneViewportToTheOther() {
        val a = StageViewport(1f, 0f, 0f)
        val b = StageViewport(3f, 100f, -50f)
        assertEquals(a, a.lerp(b, 0f))
        assertEquals(b, a.lerp(b, 1f))
        assertEquals(StageViewport(2f, 50f, -25f), a.lerp(b, 0.5f))
    }

    @Test
    fun strokeInterruptedByASecondFingerIsKeptOnlyWhenItWasAlreadyUnderWay() {
        assertFalse(keepStrokeOnPinch(elapsedMs = 40, travelled = 3f, slop = 8f))
        assertFalse(keepStrokeOnPinch(elapsedMs = 40, travelled = 30f, slop = 8f))
        assertFalse(keepStrokeOnPinch(elapsedMs = 900, travelled = 2f, slop = 8f))
        assertTrue(keepStrokeOnPinch(elapsedMs = 900, travelled = 200f, slop = 8f))
    }

    @Test
    fun strokeIsShownOnceItMovesOrLasts() {
        assertFalse(showStroke(elapsedMs = 20, travelled = 1f, slop = 8f))
        assertTrue(showStroke(elapsedMs = 20, travelled = 20f, slop = 8f))
        assertTrue(showStroke(elapsedMs = 400, travelled = 0f, slop = 8f))
    }
}
