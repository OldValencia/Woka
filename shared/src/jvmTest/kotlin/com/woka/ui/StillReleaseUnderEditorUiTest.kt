package com.woka.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.unit.IntSize
import com.woka.app.shell.EditorPresence
import com.woka.core.data.MediaItem
import com.woka.core.data.StillColorInfo
import com.woka.feature.viewer.shell.MediaViewerState
import com.woka.feature.viewer.shell.StillHandoffEffect
import com.woka.feature.viewer.shell.ViewerThumbnails
import com.woka.support.onUi
import com.woka.support.poster
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

private val FULL = poster(600, 600)
private val PREVIEW = poster(40, 40)

/** Only the preview is asked for: the effect swaps to it and lets the loader do the rest. */
private object PreviewOnly : ViewerThumbnails {
    override suspend fun full(item: MediaItem, frameIndex: Int): ImageBitmap = FULL
    override suspend fun preview(item: MediaItem, frameIndex: Int): ImageBitmap = PREVIEW
    override suspend fun sourceSize(item: MediaItem) = IntSize.Zero
    override suspend fun stillColor(item: MediaItem) = StillColorInfo.Sdr
    override fun cachedFull(item: MediaItem, frameIndex: Int) = null
}

/**
 * A big still swapped for its preview while the editor covers it (R110-002), only once the
 * editor draws its own picture rather than the viewer's (the no-blink rule, 2026-11-25), and
 * handed back to the loader on the way out.
 */
@OptIn(ExperimentalTestApi::class)
class StillReleaseUnderEditorUiTest {

    private var covered by mutableStateOf(false)
    private val item = MediaItem.Image(File("big.heic"))

    @AfterTest
    fun leave() {
        while (EditorPresence.isOpen) EditorPresence.closed()
        EditorPresence.pictureOf = null
    }

    private fun onStill(size: IntSize, block: ComposeUiTest.(MediaViewerState) -> Unit) = onUi {
        val state = MediaViewerState(item.file.absolutePath).apply {
            imageBitmap = FULL
            sourceSize = size
        }
        setContent { StillHandoffEffect(state, item, covered, PreviewOnly) }
        block(state)
    }

    @Test
    fun `a big still goes to its preview once the editor has its own picture`() = onStill(IntSize(6016, 6016)) { state ->
        covered = true
        waitForIdle()
        assertSame(FULL, state.imageBitmap, "let go while the editor still drew the viewer's picture")
        EditorPresence.pictureOf = item.file.absolutePath
        waitUntil(timeoutMillis = 5_000L) { state.stillReleased }
        assertSame(PREVIEW, state.imageBitmap)
        covered = false
        waitUntil(timeoutMillis = 5_000L) { !state.stillReleased }
    }

    @Test
    fun `a still below 24 MP stays`() = onStill(IntSize(4000, 3000)) { state ->
        covered = true
        EditorPresence.pictureOf = item.file.absolutePath
        waitForIdle()
        assertFalse(state.stillReleased, "a 12 MP picture was let go")
        assertSame(FULL, state.imageBitmap)
    }

    @Test
    fun `nothing is let go without an editor over the viewer`() = onStill(IntSize(6016, 6016)) { state ->
        EditorPresence.pictureOf = item.file.absolutePath
        waitForIdle()
        assertTrue(!state.stillReleased && state.imageBitmap === FULL)
    }
}
