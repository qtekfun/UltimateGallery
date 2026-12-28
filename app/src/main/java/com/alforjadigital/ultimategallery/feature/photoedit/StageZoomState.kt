package com.alforjadigital.ultimategallery.feature.photoedit

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** The zoom and pan of the editor stage, shared by the stage (gestures) and the screen (zoom indicator, fit button). */
@Stable
internal class StageZoomState {
    var viewport by mutableStateOf(StageViewport.FITTED)
        private set

    /** The stage as last laid out; null before the first layout. */
    var frame: StageFrame? = null

    private var animation: Job? = null

    val isZoomed: Boolean get() = viewport.isZoomed

    /** The zoom as shown, within bounds. */
    val zoom: Float get() = frame?.let { viewport.clamped(it).zoom } ?: viewport.zoom

    fun transform(centroid: Offset, pan: Offset, zoomBy: Float) {
        val f = frame ?: return
        animation?.cancel()
        viewport = viewport.clamped(f).transformed(f, centroid, pan, zoomBy)
    }

    /** Back to the whole photo. */
    fun reset(scope: CoroutineScope) = animateTo(scope, StageViewport.FITTED)

    /** Double tap: zoom in on [at], or back to the whole photo when already zoomed in. */
    fun toggle(scope: CoroutineScope, at: Offset) {
        val f = frame ?: return
        val target = if (isZoomed) StageViewport.FITTED else StageViewport.FITTED.zoomedTo(f, at, StageViewport.DOUBLE_TAP_ZOOM)
        animateTo(scope, target)
    }

    private fun animateTo(scope: CoroutineScope, target: StageViewport) {
        val start = frame?.let { viewport.clamped(it) } ?: viewport
        animation?.cancel()
        animation = scope.launch {
            animate(0f, 1f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) { t, _ -> viewport = start.lerp(target, t) }
            viewport = target
        }
    }
}

@Composable
internal fun rememberStageZoomState(key: Any?): StageZoomState = remember(key) { StageZoomState() }
