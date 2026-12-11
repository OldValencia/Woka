package com.woka.support

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import com.woka.core.data.FrameKind
import com.woka.core.data.ImageFrame
import com.woka.core.data.MediaItem
import com.woka.core.system.BundledNatives
import com.woka.feature.viewer.document.PAGE_POSITION_TAG
import com.woka.feature.viewer.document.PAGE_SHEET_TAG
import com.woka.feature.viewer.shell.MediaViewerState
import com.woka.feature.viewer.shell.ViewerMedia
import com.woka.feature.viewer.shell.frames.FrameStripModel
import org.junit.Assume.assumeTrue

/** Long enough for the worker to open [PdfFixtures.words] and read a page's text. */
const val WORDS_READ_MS = 10_000L

/** A4's width, in points: the sheet's width over it is the scale. */
private const val A4_WIDTH = 595f

/** Inside the "R" of "Revenue", and inside the "w" of "grew", in points on page 1. */
private val REVENUE = Offset(62f, 235f)
private val GREW = Offset(212f, 235f)

private val pages = FrameStripModel(frames = (0 until 3).map { ImageFrame(it, FrameKind.Sequence) })

/**
 * The point [p] on page 1 of [PdfFixtures.words], in points, as a position on its sheet: page 1 is
 * "Revenue grew this quarter" in 24 pt Helvetica from (60, 242) pt (R111-129).
 */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.pointOnPage1(p: Offset): Offset =
    p * (onNodeWithTag("${PAGE_SHEET_TAG}1").fetchSemanticsNode().size.width / A4_WIDTH)

/**
 * [PdfFixtures.words] in the viewer through the real worker (skipped where it is not built), with
 * a drag on page 1 from the "R" of "Revenue" to [to], in points, made again until the page's text
 * is read and something is selected.
 */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.selectOnPage1(fixtures: PdfFixtures, to: Offset = GREW): MediaViewerState {
    val program = runCatching { BundledNatives.executable("woka_pdf") }.getOrNull()
    assumeTrue("woka_pdf is not built for this machine: run natives/pdf/build.sh", program != null)
    val file = fixtures.words
    val state = MediaViewerState(file.absolutePath)
    setContent { ViewerUnderTest(state, listOf(MediaItem.Document(file)), ViewerMedia.Still(poster()), strip = pages) }
    waitUntil(timeoutMillis = WORDS_READ_MS) { onAllNodesWithTag(PAGE_POSITION_TAG).fetchSemanticsNodes().isNotEmpty() }
    val start = pointOnPage1(REVENUE)
    val end = pointOnPage1(to)
    waitUntil(timeoutMillis = WORDS_READ_MS) {
        onNodeWithTag("${PAGE_SHEET_TAG}1").performMouseInput {
            moveTo(start)
            press()
            repeat(6) { step -> moveTo(start + (end - start) * ((step + 1) / 6f)) }
            release()
        }
        waitForIdle()
        state.selectedText != null
    }
    return state
}
