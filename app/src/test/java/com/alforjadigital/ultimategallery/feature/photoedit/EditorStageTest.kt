package com.alforjadigital.ultimategallery.feature.photoedit

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipe
import com.alforjadigital.ultimategallery.domain.edit.Annotation
import com.alforjadigital.ultimategallery.domain.edit.EditPoint
import com.alforjadigital.ultimategallery.domain.edit.StrokeStyle
import com.alforjadigital.ultimategallery.render.edit.AnnotationPainter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h800dp-xhdpi")
class EditorStageTest {
    @get:Rule
    val rule = createComposeRule()

    private val strokes = mutableListOf<List<EditPoint>>()
    private val shapes = mutableListOf<Pair<EditPoint, EditPoint>>()
    private val taps = mutableListOf<EditPoint>()

    private val actions = StageActions(
        onStroke = { strokes += it },
        previewStroke = { Annotation.Stroke(0, it, 0, 0.01f, StrokeStyle.entries.first()) },
        onShape = { a, b -> shapes += a to b },
        previewShape = { _, _ -> null },
        onSelectAt = { _, _ -> null },
        onTransform = { _, _, _, _ -> },
        onTransformEnd = {},
        onTap = { taps += it },
        onEditText = {}
    )

    private fun show(state: PhotoEditorState, zoom: StageZoomState) {
        rule.setContent { EditorStage(state, AnnotationPainter { null }, comparing = false, actions = actions, zoom = zoom) }
        rule.waitForIdle()
    }

    private fun photo() = Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888)

    private fun pinchOut() = rule.onRoot().performTouchInput {
        pinch(
            start0 = center - Offset(40f, 0f),
            end0 = center - Offset(300f, 0f),
            start1 = center + Offset(40f, 0f),
            end1 = center + Offset(300f, 0f)
        )
    }

    @Test
    fun pinchWithTheBlurBrushZoomsAndPaintsNothing() {
        val zoom = StageZoomState()
        show(PhotoEditorState(preview = photo(), tool = EditorTool.BLUR), zoom)
        pinchOut()
        rule.waitForIdle()
        assertTrue("zoom ${zoom.zoom}", zoom.zoom > 2f)
        assertEquals(emptyList<List<EditPoint>>(), strokes)
    }

    @Test
    fun aSecondFingerLandingLateStillCancelsTheStroke() {
        val zoom = StageZoomState()
        show(PhotoEditorState(preview = photo(), tool = EditorTool.BLUR), zoom)
        rule.onRoot().performTouchInput {
            down(0, center - Offset(40f, 0f))
            advanceEventTime(30)
            moveBy(0, Offset(-6f, 0f))
            advanceEventTime(30)
            down(1, center + Offset(40f, 0f))
            repeat(10) {
                advanceEventTime(16)
                moveBy(0, Offset(-25f, 0f))
                moveBy(1, Offset(25f, 0f))
            }
            up(0)
            up(1)
        }
        rule.waitForIdle()
        assertTrue("zoom ${zoom.zoom}", zoom.isZoomed)
        assertTrue(strokes.isEmpty())
    }

    @Test
    fun aLongStrokeIsKeptWhenASecondFingerComesLater() {
        val zoom = StageZoomState()
        show(PhotoEditorState(preview = photo(), tool = EditorTool.BLUR), zoom)
        rule.onRoot().performTouchInput {
            down(0, center - Offset(100f, 0f))
            repeat(20) {
                advanceEventTime(16)
                moveBy(0, Offset(5f, 0f))
            }
            down(1, center + Offset(150f, 100f))
            advanceEventTime(16)
            moveBy(1, Offset(30f, 30f))
            up(0)
            up(1)
        }
        rule.waitForIdle()
        assertEquals(1, strokes.size)
    }

    @Test
    fun oneFingerStillPaints() {
        val zoom = StageZoomState()
        show(PhotoEditorState(preview = photo(), tool = EditorTool.BLUR), zoom)
        rule.onRoot().performTouchInput { swipe(center - Offset(100f, 0f), center + Offset(100f, 0f), 400) }
        rule.waitForIdle()
        assertEquals(1, strokes.size)
        assertTrue(strokes[0].size > 2)
        assertEquals(1f, zoom.zoom, 1e-4f)
    }

    @Test
    fun pinchWithAShapeToolDrawsNoShape() {
        val zoom = StageZoomState()
        show(PhotoEditorState(preview = photo(), tool = EditorTool.DRAW, draw = DrawSettings(mode = DrawMode.RECTANGLE)), zoom)
        pinchOut()
        rule.waitForIdle()
        assertTrue(zoom.isZoomed)
        assertTrue(shapes.isEmpty())
    }

    @Test
    fun pinchWithTheBackgroundTapToolZoomsWithoutRemoving() {
        val zoom = StageZoomState()
        show(PhotoEditorState(preview = photo(), tool = EditorTool.BACKGROUND, background = BackgroundSettings(mode = BackgroundMode.TAP)), zoom)
        pinchOut()
        rule.waitForIdle()
        assertTrue(zoom.isZoomed)
        assertTrue(taps.isEmpty())
    }

    @Test
    fun paintingWhileZoomedLandsOnThePhotoPointUnderTheFinger() {
        val zoom = StageZoomState()
        show(PhotoEditorState(preview = photo(), tool = EditorTool.BLUR), zoom)
        pinchOut()
        rule.waitForIdle()
        var fit: Fit? = null
        rule.runOnIdle { fit = zoom.viewport.fit(zoom.frame!!) }
        var start = Offset.Zero
        rule.onRoot().performTouchInput {
            start = center
            swipe(center, center + Offset(60f, 0f), 400)
        }
        rule.waitForIdle()
        val expected = fit!!.toPoint(start)
        assertEquals(expected.x, strokes.single().first().x, 1e-3f)
        assertEquals(expected.y, strokes.single().first().y, 1e-3f)
    }

    @Test
    fun adjustToolPinchesToo() {
        val zoom = StageZoomState()
        show(PhotoEditorState(preview = photo(), tool = EditorTool.ADJUST), zoom)
        pinchOut()
        rule.waitForIdle()
        assertTrue(zoom.isZoomed)
    }
}
