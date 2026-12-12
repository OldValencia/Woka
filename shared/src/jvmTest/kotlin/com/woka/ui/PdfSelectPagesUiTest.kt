package com.woka.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import com.woka.core.data.FrameKind
import com.woka.core.data.ImageFrame
import com.woka.core.data.MediaItem
import com.woka.core.system.BundledNatives
import com.woka.feature.viewer.document.DOCUMENT_STAGE_TAG
import com.woka.feature.viewer.document.PAGE_POSITION_TAG
import com.woka.feature.viewer.document.PAGE_SHEET_TAG
import com.woka.feature.viewer.document.PDF_SELECTION_TAG
import com.woka.feature.viewer.shell.MediaViewerState
import com.woka.feature.viewer.shell.ViewerMedia
import com.woka.feature.viewer.shell.frames.FrameStripModel
import com.woka.support.PdfFixtures
import com.woka.support.ViewerUnderTest
import com.woka.support.WORDS_READ_MS
import com.woka.support.onViewer
import com.woka.support.poster
import org.junit.Assume.assumeTrue
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** A4's width, in points: a sheet's width over it is the scale. */
private const val A4_WIDTH = 595f

/** Inside the "R" of "Revenue" on page 1, and inside the last "l" of "Costs fell" on page 3, in points. */
private val REVENUE = Offset(62f, 235f)
private val FELL = Offset(156f, 235f)

/** Inside the "w" of "grew" on page 1, in points: a glyph away from [REVENUE]. */
private val WARM = Offset(212f, 235f)

private val pages = FrameStripModel(frames = (0 until 3).map { ImageFrame(it, FrameKind.Sequence) })

/**
 * Selecting text over pages (1.1.2), through the real worker (skipped where it is not built), on
 * find's three pages: "Revenue grew this quarter" on page 1, nothing on page 2, and "Costs fell" over
 * "and revenue rose" on page 3.
 */
@OptIn(ExperimentalTestApi::class)
class PdfSelectPagesUiTest {

    private val folder = Files.createTempDirectory("woka-pdf-select-pages").toFile()

    @AfterTest
    fun deleteFixtures() {
        folder.deleteRecursively()
    }

    private fun ComposeUiTest.reading(): MediaViewerState {
        val program = runCatching { BundledNatives.executable("woka_pdf") }.getOrNull()
        assumeTrue("woka_pdf is not built for this machine: run natives/pdf/build.sh", program != null)
        val file = PdfFixtures(folder).words
        val state = MediaViewerState(file.absolutePath)
        setContent { ViewerUnderTest(state, listOf(MediaItem.Document(file)), ViewerMedia.Still(poster()), strip = pages) }
        waitUntil(timeoutMillis = WORDS_READ_MS) { onAllNodesWithTag(PAGE_POSITION_TAG).fetchSemanticsNodes().isNotEmpty() }
        return state
    }

    /** The point [p], in points on page [page], as a position on page 1's sheet. */
    private fun ComposeUiTest.onPage1(page: Int, p: Offset): Offset {
        val first = onNodeWithTag("${PAGE_SHEET_TAG}1").fetchSemanticsNode()
        val sheet = onNodeWithTag("$PAGE_SHEET_TAG$page").fetchSemanticsNode()
        return sheet.positionInRoot - first.positionInRoot + p * (sheet.size.width / A4_WIDTH)
    }

    @Test
    fun `a drag from page 1 onto page 3 selects to there, joined by a line break`() = onViewer(0) {
        val state = reading()
        runOnIdle { state.pagesAcross = 3 }
        waitUntil(timeoutMillis = WORDS_READ_MS) { onAllNodesWithTag("${PAGE_SHEET_TAG}3").fetchSemanticsNodes().isNotEmpty() }
        waitUntil(timeoutMillis = WORDS_READ_MS) {
            val start = onPage1(1, REVENUE)
            val end = onPage1(3, FELL)
            onNodeWithTag("${PAGE_SHEET_TAG}1").performMouseInput {
                moveTo(start)
                press()
                repeat(8) { step -> moveTo(start + (end - start) * ((step + 1) / 8f)) }
                release()
            }
            waitForIdle()
            state.selectedText?.contains("Costs") == true
        }
        assertEquals("Revenue grew this quarter\nCosts fell", state.selectedText)
        onNodeWithTag("${PDF_SELECTION_TAG}1").assertIsDisplayed()
        onNodeWithTag("${PDF_SELECTION_TAG}3").assertIsDisplayed()
    }

    @Test
    fun `held at the stage's bottom, a drag scrolls on and selects the pages it reaches`() = onViewer(0) {
        val state = reading()
        val start = onPage1(1, REVENUE)
        val stage = onNodeWithTag(DOCUMENT_STAGE_TAG).fetchSemanticsNode()
        val first = onNodeWithTag("${PAGE_SHEET_TAG}1").fetchSemanticsNode()
        val bottom = Offset(start.x, stage.positionInRoot.y + stage.size.height - 4f - first.positionInRoot.y)
        // Page 1's text read first: a short drag selects once it is. Not from the long drag's glyph,
        // or the long drag's press would be its double-click.
        val warm = onPage1(1, WARM)
        waitUntil(timeoutMillis = WORDS_READ_MS) {
            onNodeWithTag("${PAGE_SHEET_TAG}1").performMouseInput {
                moveTo(warm)
                press()
                moveTo(warm + Offset(60f, 0f))
                release()
            }
            waitForIdle()
            state.selectedText != null
        }
        onNodeWithTag("${PAGE_SHEET_TAG}1").performMouseInput {
            moveTo(start)
            press()
            repeat(8) { step -> moveTo(start + (bottom - start) * ((step + 1) / 8f)) }
        }
        waitUntil(timeoutMillis = WORDS_READ_MS) { state.selectedText?.contains("Costs fell") == true }
        onNodeWithTag(DOCUMENT_STAGE_TAG).performMouseInput { release() }
        waitForIdle()
        // Below page 3's last line, at its left: to the glyph nearest there, the "a" of "and".
        assertEquals("Revenue grew this quarter\nCosts fell\na", state.selectedText)
    }
}
