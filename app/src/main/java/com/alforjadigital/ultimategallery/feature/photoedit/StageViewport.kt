package com.alforjadigital.ultimategallery.feature.photoedit

import androidx.compose.ui.geometry.Offset
import com.alforjadigital.ultimategallery.domain.edit.EditPoint
import kotlin.math.max
import kotlin.math.min

/** Where the photo sits on the stage: its top left corner, the stage pixels per preview pixel and the preview size. */
internal data class Fit(val left: Float, val top: Float, val scale: Float, val width: Int, val height: Int) {
    fun toPoint(p: Offset) = EditPoint((p.x - left) / (width * scale), (p.y - top) / (height * scale))

    fun contains(p: Offset) = p.x in left..left + width * scale && p.y in top..top + height * scale
}

/**
 * The stage and the photo in it: a [stageWidth] x [stageHeight] area with [pad] kept free around the photo when it is
 * fitted, and the [imageWidth] x [imageHeight] preview.
 */
internal data class StageFrame(val stageWidth: Float, val stageHeight: Float, val imageWidth: Int, val imageHeight: Int, val pad: Float) {
    /** Stage pixels per preview pixel when the whole photo fits. */
    val fitScale: Float
        get() = min((stageWidth - 2 * pad) / imageWidth, (stageHeight - 2 * pad) / imageHeight).coerceAtLeast(MIN_FIT_SCALE)

    val center: Offset get() = Offset(stageWidth / 2f, stageHeight / 2f)

    private companion object {
        const val MIN_FIT_SCALE = 0.01f
    }
}

/**
 * How far the stage is zoomed in and moved: [zoom] times the fitted size, with the photo's center [offsetX], [offsetY]
 * stage pixels away from the stage center. View state only: it never changes the edit.
 */
internal data class StageViewport(val zoom: Float = 1f, val offsetX: Float = 0f, val offsetY: Float = 0f) {
    val isZoomed: Boolean get() = zoom > 1f + ZOOM_EPSILON

    /** Where the photo is drawn in [frame]. */
    fun fit(frame: StageFrame): Fit {
        val v = clamped(frame)
        val scale = frame.fitScale * v.zoom
        val w = frame.imageWidth * scale
        val h = frame.imageHeight * scale
        return Fit(frame.center.x + v.offsetX - w / 2f, frame.center.y + v.offsetY - h / 2f, scale, frame.imageWidth, frame.imageHeight)
    }

    /**
     * One step of a pinch: zoom by [zoomBy] around [centroid] (stage pixels; that point of the photo stays under the
     * fingers) and move by [pan]. The result is kept within [MIN_ZOOM]..[MAX_ZOOM] and within the bounds.
     */
    fun transformed(frame: StageFrame, centroid: Offset, pan: Offset, zoomBy: Float): StageViewport {
        val newZoom = (zoom * zoomBy).coerceIn(MIN_ZOOM, MAX_ZOOM)
        val factor = newZoom / zoom
        val photoCenter = frame.center + Offset(offsetX, offsetY)
        val newCenter = centroid + pan - (centroid - photoCenter) * factor
        val moved = newCenter - frame.center
        return StageViewport(newZoom, moved.x, moved.y).clamped(frame)
    }

    /** Zoomed to [targetZoom] with the photo point under [at] (stage pixels) brought as close to it as the bounds allow. */
    fun zoomedTo(frame: StageFrame, at: Offset, targetZoom: Float): StageViewport = transformed(frame, at, Offset.Zero, targetZoom / zoom)

    /** This viewport with the offset limited so that the photo never leaves more than the fitted margin empty. */
    fun clamped(frame: StageFrame): StageViewport {
        val z = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        val scale = frame.fitScale * z
        val maxX = max(0f, (frame.imageWidth * scale - frame.stageWidth) / 2f + frame.pad)
        val maxY = max(0f, (frame.imageHeight * scale - frame.stageHeight) / 2f + frame.pad)
        return StageViewport(z, offsetX.coerceIn(-maxX, maxX), offsetY.coerceIn(-maxY, maxY))
    }

    /** A step between this viewport and [to]; [t] runs from 0 to 1. */
    fun lerp(to: StageViewport, t: Float): StageViewport =
        StageViewport(zoom + (to.zoom - zoom) * t, offsetX + (to.offsetX - offsetX) * t, offsetY + (to.offsetY - offsetY) * t)

    companion object {
        const val MIN_ZOOM = 1f
        const val MAX_ZOOM = 8f
        const val DOUBLE_TAP_ZOOM = 2.5f
        private const val ZOOM_EPSILON = 0.01f
        val FITTED = StageViewport()
    }
}

/**
 * Whether a one-finger stroke that a second finger interrupts is kept: only when it already lasted longer than
 * [graceMs] and travelled more than [slop]. Otherwise the fingers were landing for a pinch and the stroke is dropped,
 * so zooming never paints.
 */
internal fun keepStrokeOnPinch(elapsedMs: Long, travelled: Float, slop: Float, graceMs: Long = PINCH_GRACE_MS): Boolean =
    elapsedMs > graceMs && travelled > slop

/** Whether a stroke in progress is shown yet: it waits a moment so a pinch that starts with one finger doesn't flash a dot. */
internal fun showStroke(elapsedMs: Long, travelled: Float, slop: Float, graceMs: Long = PINCH_GRACE_MS): Boolean = elapsedMs > graceMs || travelled > slop

internal const val PINCH_GRACE_MS = 150L
