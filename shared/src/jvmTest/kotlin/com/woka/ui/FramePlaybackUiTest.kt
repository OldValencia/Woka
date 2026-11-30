package com.woka.ui

import androidx.compose.runtime.SideEffect
import androidx.compose.ui.test.ExperimentalTestApi
import com.woka.core.data.FrameKind
import com.woka.core.data.ImageFrame
import com.woka.core.data.MediaItem
import com.woka.core.ui.components.frames.FrameTransport
import com.woka.core.ui.components.frames.durationMs
import com.woka.core.ui.image.AppliedStillEdits
import com.woka.feature.editor.core.EditCapability
import com.woka.feature.editor.core.EditDocument
import com.woka.feature.editor.core.EditLayers
import com.woka.feature.editor.core.EditSaveResult
import com.woka.feature.editor.core.EditScope
import com.woka.feature.editor.core.EditorToolRegistry
import com.woka.feature.editor.core.ToolOp
import com.woka.feature.editor.core.gifSpeedOp
import com.woka.feature.editor.engine.image.ImageEditorEngine
import com.woka.feature.editor.engine.image.RecipeStillEdits
import com.woka.feature.editor.recipe.EditRecipe
import com.woka.feature.editor.tools.transform.TransformTool
import com.woka.feature.viewer.shell.MediaViewerState
import com.woka.feature.viewer.shell.frames.FramePauseRequestEffect
import com.woka.feature.viewer.shell.frames.FramePlaybackEffect
import com.woka.feature.viewer.shell.frames.FrameStripModel
import com.woka.feature.viewer.shell.frames.rememberFrameStrip
import com.woka.feature.viewer.shell.frames.rememberViewerFrameTransport
import com.woka.fixtures.ANIM_GIF
import com.woka.fixtures.SampleMedia
import com.woka.support.onUi
import com.woka.support.onUiWithSettings
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class FramePlaybackUiTest {

    private fun animation(count: Int = 3) = FrameStripModel(
        frames = (0 until count).map {
            ImageFrame(it, if (it == 0) FrameKind.Primary else FrameKind.Sequence, durationMs = 20)
        }
    )

    /** A burst: frames, no durations. It must behave exactly as it always has. */
    private fun burst() = FrameStripModel(
        frames = (0..2).map { ImageFrame(it, if (it == 0) FrameKind.Primary else FrameKind.Sequence) }
    )

    private fun state() = MediaViewerState("D:/Photos/anim.gif")

    @Test
    fun `saving and reverting refresh the mounted GIF and Original peeks at source timing`() =
        onUiWithSettings { settings ->
            val fixture = SampleMedia.file(ANIM_GIF)
            val file = Files.createTempFile("woka-viewer", ".gif").toFile()
            try {
                fixture.copyTo(file, overwrite = true)
                val registry = EditorToolRegistry(listOf(TransformTool), settings)
                AppliedStillEdits.install(RecipeStillEdits(registry))
                val visual = ToolOp("transform", TransformTool.defaults().with(TransformTool.RotateRight, true))
                assertTrue(EditRecipe.write(file, EditDocument(listOf(visual))).isSuccess)
                val engine = ImageEditorEngine(file, 0, registry, EditCapability.Recorded)
                val item = MediaItem.Image(file)
                val state = MediaViewerState(file.absolutePath)
                var transport: FrameTransport? = null
                setContent {
                    val strip = rememberFrameStrip(item)
                    val next = rememberViewerFrameTransport(state, strip)
                    SideEffect { transport = next }
                }
                waitUntil(timeoutMillis = 10_000) { transport?.durationMs() == 960L }
                runOnIdle { state.frameSpeed = 1.5f }
                runBlocking {
                    val document = EditDocument(engine.storedDocument().ops + gifSpeedOp(2f))
                    assertTrue(engine.save(EditLayers(document)) is EditSaveResult.Saved)
                }
                waitUntil(timeoutMillis = 10_000) { transport?.durationMs() == 480L }
                assertEquals(1.5f, transport?.speed)
                runOnIdle { state.original.hold(true) }
                waitUntil { transport?.durationMs() == 960L }
                runOnIdle { state.original.hold(false) }
                waitUntil { transport?.durationMs() == 480L }
                runBlocking { assertTrue(engine.revert(EditScope.AllFrames, 0) is EditSaveResult.Saved) }
                waitUntil(timeoutMillis = 10_000) { transport?.durationMs() == 960L }
            } finally {
                file.delete()
            }
        }

    @Test
    fun `an animation advances its frame and comes back round`() {
        val state = state()
        onUi {
            setContent { FramePlaybackEffect(state, animation()) }
            waitUntil("the frame advances") { state.frameIndex > 0 }
            waitUntil("the loop wraps") { state.frameIndex == 0 && state.isFramePlaying }
        }
    }

    @Test
    fun `a burst never advances on its own`() {
        val state = state()
        onUi {
            setContent { FramePlaybackEffect(state, burst()) }
            mainClock.advanceTimeBy(500)
            assertEquals(0, state.frameIndex, "a set with no durations was played")
        }
    }

    @Test
    fun `a paused animation stands still`() {
        val state = state().also { it.isFramePlaying = false }
        onUi {
            setContent { FramePlaybackEffect(state, animation()) }
            mainClock.advanceTimeBy(500)
            assertEquals(0, state.frameIndex)
        }
    }

    @Test
    fun `the play-pause request toggles an animation and ignores a burst`() {
        val state = state()
        onUi {
            setContent { FramePauseRequestEffect(state, animation()) }
            waitForIdle()
            assertTrue(state.isFramePlaying, "a raise that never happened toggled something")

            state.playPauseEvent.raise()
            waitForIdle()
            assertFalse(state.isFramePlaying)

            state.playPauseEvent.raise()
            waitForIdle()
            assertTrue(state.isFramePlaying, "two taps must be two toggles")
        }
        val still = state()
        onUi {
            setContent { FramePauseRequestEffect(still, burst()) }
            still.playPauseEvent.raise()
            waitForIdle()
            assertTrue(still.isFramePlaying, "a burst has no clock to pause")
        }
    }
}
