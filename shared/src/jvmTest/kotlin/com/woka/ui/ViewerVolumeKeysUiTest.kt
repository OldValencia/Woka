package com.woka.ui

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.woka.core.data.MediaItem
import com.woka.feature.viewer.shell.mediaViewerKeyHandler
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * ↑/↓ step the volume only on a film or a track (R111-004). On a still they showed the volume
 * popover and changed the saved volume the next film plays at. Every case runs with no player
 * (`videoState` null): that is a still, and a film or a track before its player is ready.
 */
@OptIn(ExperimentalTestApi::class)
class ViewerVolumeKeysUiTest {

    @Test
    fun `on an image the arrows leave the volume alone`() =
        assertEquals(emptyList(), volumeStepsOn(MediaItem.Image(File("still.jpg"))))

    @Test
    fun `on a film before its player is ready the arrows step the volume`() =
        assertEquals(listOf(0.6f, 0.4f), volumeStepsOn(MediaItem.Video(File("film.mp4"))))

    @Test
    fun `on a track the arrows step the volume`() =
        assertEquals(listOf(0.6f, 0.4f), volumeStepsOn(MediaItem.Audio(File("track.mp3"))))

    /** Presses ↑ then ↓ at 50 % and returns every volume the handler asked for. */
    private fun volumeStepsOn(item: MediaItem): List<Float> {
        val asked = mutableListOf<Float>()
        runComposeUiTest {
            showHandler(item) { asked += it }
            onNodeWithTag(TAG).performKeyInput { pressKey(Key.DirectionUp) }
            onNodeWithTag(TAG).performKeyInput { pressKey(Key.DirectionDown) }
            waitForIdle()
        }
        return asked.map { Math.round(it * 10) / 10f }
    }

    private fun ComposeUiTest.showHandler(item: MediaItem, onVolumeChange: (Float) -> Unit) {
        setContent {
            val focus = remember { FocusRequester() }
            Box(
                Modifier.size(100.dp)
                    .testTag(TAG)
                    .mediaViewerKeyHandler(
                        currentId = item.file.absolutePath,
                        mediaItems = listOf(item),
                        videoState = null,
                        mediaVolume = 0.5f,
                        onClose = {},
                        onSkip = {},
                        onNavigate = { _, _ -> },
                        onVolumeChange = onVolumeChange,
                        onPlayPause = {},
                        onCopy = {},
                        onInfo = {},
                        onZoom = {},
                        onStepFrame = {},
                        onToggleFullscreen = {}
                    )
                    .focusRequester(focus)
                    .focusable()
            )
            LaunchedEffect(Unit) { focus.requestFocus() }
        }
        waitForIdle()
    }

    private companion object {
        const val TAG = "volume-keys"
    }
}
