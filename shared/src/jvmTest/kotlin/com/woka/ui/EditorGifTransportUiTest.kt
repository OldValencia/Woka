package com.woka.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.rightClick
import com.woka.app.shell.TopBarAccessoriesState
import com.woka.core.ui.components.frames.FrameTransport
import com.woka.core.ui.components.frames.durationMs
import com.woka.feature.editor.FrameClockStart
import com.woka.feature.editor.core.EditCapability
import com.woka.feature.editor.core.EditDocument
import com.woka.feature.editor.core.ToolDomain
import com.woka.feature.editor.core.gifSpeed
import com.woka.feature.editor.engine.image.ImageEditorEngine
import com.woka.fixtures.ANIM_GIF
import com.woka.fixtures.ANIM_WEBP
import com.woka.fixtures.SampleMedia
import com.woka.support.EditorUnderShell
import com.woka.support.FixtureTool
import com.woka.support.MainDispatcherRule
import com.woka.support.onEditor
import com.woka.support.onUi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Rule
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class, ExperimentalTestApi::class)
class EditorGifTransportUiTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule(UnconfinedTestDispatcher())

    private val tool = FixtureTool(id = "adjust", domain = ToolDomain.Color)

    private fun onGif(
        name: String = ANIM_GIF,
        block: ComposeUiTest.(FrameTransport, () -> EditDocument, ImageEditorEngine) -> Unit
    ) {
        val fixture = SampleMedia.file(name)
        val file = Files.createTempFile("woka-editor", ".${fixture.extension}").toFile()
        try {
            fixture.copyTo(file, overwrite = true)
            onEditor(listOf(tool), file = file) { harness ->
                val clock = FrameClockStart(playing = false, loop = false)
                val engine = ImageEditorEngine(file, 5, harness.registry, EditCapability.Recorded, clock)
                onUi {
                    setContent {
                        EditorUnderShell(harness = harness, accessories = TopBarAccessoriesState(), engine = engine)
                    }
                    waitUntil(timeoutMillis = 10_000) {
                        onAllNodesWithTag("frame-transport").fetchSemanticsNodes().isNotEmpty()
                    }
                    block(assertNotNull(engine.frameTransport), { harness.session.document.value }, engine)
                }
            }
        } finally {
            file.delete()
        }
    }

    private fun ComposeUiTest.speedSlider() = onNodeWithTag("frame-speed-slider").also {
        onNodeWithTag("frame-transport-speed").performMouseInput { moveTo(center) }
        waitForIdle()
    }

    @Test
    fun `a speed drag is one undo and a right click clears the op`() = onGif { transport, document, _ ->
        val originalDuration = transport.durationMs()
        speedSlider().performMouseInput {
            moveTo(center)
            press()
            moveTo(Offset(width * 0.75f, centerY))
            moveTo(Offset(width - 1f, centerY))
        }
        waitForIdle()
        assertEquals(5f, document().gifSpeed())
        assertNotNull(document().pending)
        assertTrue(transport.durationMs() < originalDuration)
        onNodeWithTag("frame-speed-slider").performMouseInput { release() }
        waitForIdle()
        assertNull(document().pending)
        onNodeWithTag("editor-undo").performClick()
        waitForIdle()
        assertTrue(document().isEmpty)
        assertEquals(originalDuration, transport.durationMs())
        onNodeWithTag("editor-redo").performClick()
        waitForIdle()
        assertEquals(5f, document().gifSpeed())
        speedSlider().performMouseInput { rightClick(center) }
        waitForIdle()
        assertTrue(document().isEmpty)
    }

    @Test
    fun `webp speed stays in the transport`() = onGif(ANIM_WEBP) { transport, document, _ ->
        speedSlider().performMouseInput { click(Offset(width - 1f, centerY)) }
        waitForIdle()
        assertEquals(5f, transport.speed)
        assertTrue(document().isEmpty)
    }

    @Test
    fun `a strip click pauses there and leaves the edit alone`() = onGif { transport, document, _ ->
        onNodeWithTag("frame-transport-play").performClick()
        waitForIdle()
        assertTrue(transport.isPlaying)
        waitUntil(timeoutMillis = 10_000) {
            onAllNodesWithContentDescription("Frame 3").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithContentDescription("Frame 3").performClick()
        waitForIdle()
        assertFalse(transport.isPlaying, "a frame chosen by hand kept playing")
        assertEquals(2, transport.frameIndex)
        assertTrue(document().isEmpty, "walking the frames wrote an edit")
    }

    @Test
    fun `the editor inherits the viewer clock and steps one frame at a time`() = onGif { transport, _, engine ->
        assertEquals(5, transport.frameIndex)
        assertFalse(transport.isPlaying)
        assertFalse(transport.loop)
        assertEquals(1f, transport.speed)
        onAllNodesWithText("All frames").assertCountEquals(0)
        onNodeWithTag("frame-transport-forward").performClick()
        waitForIdle()
        assertEquals(6, transport.frameIndex)
        assertTrue(engine.timelineKey(Key.Comma))
        assertTrue(engine.timelineKey(Key.Comma))
        assertEquals(4, transport.frameIndex)
    }
}
