package com.woka.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.ScrollWheel
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import com.woka.core.data.FrameKind
import com.woka.core.data.ImageFrame
import com.woka.core.data.MediaItem
import com.woka.core.system.BundledNatives
import com.woka.feature.viewer.document.DOCUMENT_STAGE_TAG
import com.woka.feature.viewer.document.PAGE_POSITION_TAG
import com.woka.feature.viewer.shell.MediaViewerState
import com.woka.feature.viewer.shell.ViewerMedia
import com.woka.feature.viewer.shell.frames.FrameStripModel
import com.woka.support.LONG_PAGES
import com.woka.support.PdfFixtures
import com.woka.support.VIEWER
import com.woka.support.ViewerUnderTest
import com.woka.support.onViewer
import com.woka.support.poster
import org.junit.Assume.assumeTrue
import java.nio.file.Files
import kotlin.math.abs
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertTrue

/** Long enough for the worker to open the document and draw the first rows. */
private const val OPEN_MS = 10_000L

/** How many frames after a notch the page is watched. */
private const val WATCHED_FRAMES = 6

private val pages = FrameStripModel(frames = (0 until LONG_PAGES).map { ImageFrame(it, FrameKind.Sequence) })

/**
 * Ctrl + wheel on a PDF (1.1.2's fix): the point of the page under the cursor stays under it in
 * every frame after a notch, the first one included, through the real worker (skipped where it is
 * not built). It jerked: the first frame drew the new scale at the old scroll position.
 */
@OptIn(ExperimentalTestApi::class)
class PdfZoomHoldsUiTest {

    private val folder = Files.createTempDirectory("woka-pdf-zoom").toFile()
    private val fixtures = PdfFixtures(folder)

    @AfterTest
    fun deleteFixtures() {
        folder.deleteRecursively()
    }

    private fun ComposeUiTest.read(items: List<MediaItem>): MediaViewerState {
        val program = runCatching { BundledNatives.executable("woka_pdf") }.getOrNull()
        assumeTrue("woka_pdf is not built for this machine: run natives/pdf/build.sh", program != null)
        val state = MediaViewerState(items[0].file.absolutePath)
        setContent { ViewerUnderTest(state, items, ViewerMedia.Still(poster()), strip = pages) }
        waitUntil(timeoutMillis = OPEN_MS) { onAllNodesWithTag(PAGE_POSITION_TAG).fetchSemanticsNodes().isNotEmpty() }
        return state
    }

    /** Page 1's height in px, unclipped: zoomed in, the page runs past the stage's edges. */
    private fun ComposeUiTest.pageOneHeight(): Int = onNodeWithTag("pdf-page-1").fetchSemanticsNode().size.height

    /** Where [at], in the root's px, falls on page 1, in px of the page as it is now drawn. */
    private fun ComposeUiTest.onPageOne(at: Offset): Offset {
        val page = onNodeWithTag("pdf-page-1").fetchSemanticsNode()
        return at - page.positionInRoot
    }

    private fun ComposeUiTest.notch(at: Offset, delta: Float) {
        onNodeWithTag(VIEWER).performKeyInput { keyDown(Key.CtrlLeft) }
        onNodeWithTag(DOCUMENT_STAGE_TAG).performMouseInput {
            moveTo(at - onNodeWithTag(DOCUMENT_STAGE_TAG).fetchSemanticsNode().boundsInRoot.topLeft)
            scroll(delta, ScrollWheel.Vertical)
        }
        onNodeWithTag(VIEWER).performKeyInput { keyUp(Key.CtrlLeft) }
    }

    @Test
    fun `the point under the cursor holds still in every frame of a zoom`() = onViewer(0) {
        val state = read(listOf(MediaItem.Document(fixtures.long)))
        val stage = onNodeWithTag(DOCUMENT_STAGE_TAG).fetchSemanticsNode().boundsInRoot
        val cursor = Offset(stage.center.x, stage.top + stage.height * 0.4f)
        // In, until the page is wider than the stage and scrolls sideways too, then out.
        var wideNotches = 0
        for (delta in List(10) { -1f } + listOf(1f, 1f)) {
            waitForIdle()
            val held = onPageOne(cursor)
            val heldHeight = pageOneHeight()
            val wide = onNodeWithTag("pdf-page-1").fetchSemanticsNode().size.width > stage.width
            if (wide) wideNotches++
            val before = state.sizeMode
            mainClock.autoAdvance = false
            notch(cursor, delta)
            repeat(WATCHED_FRAMES) { frame ->
                mainClock.advanceTimeByFrame()
                val ratio = pageOneHeight().toFloat() / heldHeight
                val now = onPageOne(cursor)
                val drift = Offset(abs(now.x - held.x * ratio), abs(now.y - held.y * ratio))
                assertTrue(drift.y <= 1.5f, "frame $frame of notch $delta: the point moved ${drift.y} px down")
                if (wide) {
                    assertTrue(drift.x <= 1.5f, "frame $frame of notch $delta: the point moved ${drift.x} px across")
                }
            }
            mainClock.autoAdvance = true
            assertTrue(state.sizeMode != before, "the notch zoomed")
        }
        assertTrue(wideNotches >= 3, "only $wideNotches notches zoomed a page wider than the stage")
    }
}
