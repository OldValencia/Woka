package com.woka.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import com.woka.core.data.FrameKind
import com.woka.core.data.ImageFrame
import com.woka.core.data.MediaItem
import com.woka.core.system.BundledNatives
import com.woka.feature.viewer.document.PAGE_POSITION_TAG
import com.woka.feature.viewer.document.PAGE_SHEET_TAG
import com.woka.feature.viewer.document.PDF_SELECTION_TAG
import com.woka.feature.viewer.shell.MediaViewerState
import com.woka.feature.viewer.shell.ViewerMedia
import com.woka.feature.viewer.shell.frames.FrameStripModel
import com.woka.support.PdfFixtures
import com.woka.support.VIEWER
import com.woka.support.ViewerUnderTest
import com.woka.support.WORDS_READ_MS
import com.woka.support.onViewer
import com.woka.support.poster
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import java.awt.GraphicsEnvironment
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** A4's width, in points: a sheet's width over it is the scale. */
private const val A4_WIDTH = 595f

/** Inside the "R" of "Revenue" and the "w" of "grew" on page 1, the last "l" of "Costs fell" on page 3, in points. */
private val REVENUE = Offset(62f, 235f)
private val GREW = Offset(212f, 235f)
private val FELL = Offset(156f, 235f)

private val pages = FrameStripModel(frames = (0 until 3).map { ImageFrame(it, FrameKind.Sequence) })

/**
 * A triple-click, Shift+click and Ctrl+A (1.1.2), through the real worker (skipped where it is not
 * built), on find's three pages: "Revenue grew this quarter", nothing, "Costs fell" over "and revenue rose".
 */
@OptIn(ExperimentalTestApi::class)
class PdfSelectKeysUiTest {

    private val folder = Files.createTempDirectory("woka-pdf-select-keys").toFile()

    @AfterTest
    fun deleteFixtures() {
        folder.deleteRecursively()
    }

    /** The three pages in one row, once page 1's text is read: a double-click selects a word then. */
    private fun ComposeUiTest.reading(): MediaViewerState {
        val program = runCatching { BundledNatives.executable("woka_pdf") }.getOrNull()
        assumeTrue("woka_pdf is not built for this machine: run natives/pdf/build.sh", program != null)
        val file = PdfFixtures(folder).words
        val state = MediaViewerState(file.absolutePath)
        setContent { ViewerUnderTest(state, listOf(MediaItem.Document(file)), ViewerMedia.Still(poster()), strip = pages) }
        waitUntil(timeoutMillis = WORDS_READ_MS) { onAllNodesWithTag(PAGE_POSITION_TAG).fetchSemanticsNodes().isNotEmpty() }
        runOnIdle { state.pagesAcross = 3 }
        waitUntil(timeoutMillis = WORDS_READ_MS) { onAllNodesWithTag("${PAGE_SHEET_TAG}3").fetchSemanticsNodes().isNotEmpty() }
        waitUntil(timeoutMillis = WORDS_READ_MS) {
            onNodeWithTag("${PAGE_SHEET_TAG}1").performMouseInput { doubleClick(onPage1(1, GREW)) }
            waitForIdle()
            state.selectedText != null
        }
        return state
    }

    /** The point [p], in points on page [page], as a position on page 1's sheet. */
    private fun ComposeUiTest.onPage1(page: Int, p: Offset): Offset {
        val first = onNodeWithTag("${PAGE_SHEET_TAG}1").fetchSemanticsNode()
        val sheet = onNodeWithTag("$PAGE_SHEET_TAG$page").fetchSemanticsNode()
        return sheet.positionInRoot - first.positionInRoot + p * (sheet.size.width / A4_WIDTH)
    }

    @Test
    fun `a triple-click selects the line`() = onViewer(0) {
        val state = reading()
        val at = onPage1(1, GREW)
        mainClock.advanceTimeBy(1_000)
        onNodeWithTag("${PAGE_SHEET_TAG}1").performMouseInput {
            click(at)
            click(at)
            click(at)
        }
        waitForIdle()
        assertEquals("Revenue grew this quarter", state.selectedText)
    }

    @Test
    fun `a click, then a Shift+click on page 3, selects between them`() = onViewer(0) {
        val state = reading()
        mainClock.advanceTimeBy(1_000)
        onNodeWithTag("${PAGE_SHEET_TAG}1").performMouseInput { click(onPage1(1, REVENUE)) }
        waitForIdle()
        onNodeWithTag(VIEWER).performKeyInput { keyDown(Key.ShiftLeft) }
        onNodeWithTag("${PAGE_SHEET_TAG}1").performMouseInput { click(onPage1(3, FELL)) }
        onNodeWithTag(VIEWER).performKeyInput { keyUp(Key.ShiftLeft) }
        waitForIdle()
        assertEquals("Revenue grew this quarter\nCosts fell", state.selectedText)
    }

    @Test
    fun `Ctrl+A selects every page, and Ctrl+C copies it`() = onViewer(0) {
        assumeFalse("no clipboard without a display", GraphicsEnvironment.isHeadless())
        val state = reading()
        onNodeWithTag(VIEWER).performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.A) } }
        waitForIdle()
        onNodeWithTag("${PDF_SELECTION_TAG}1").assertIsDisplayed()
        onNodeWithTag("${PDF_SELECTION_TAG}3").assertIsDisplayed()
        assertEquals("Revenue grew this quarter\nCosts fell\nand revenue rose", state.selectedText)
        onNodeWithTag(VIEWER).performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.C) } }
        waitForIdle()
        val copied = Toolkit.getDefaultToolkit().systemClipboard.getData(DataFlavor.stringFlavor)
        assertEquals("Revenue grew this quarter\nCosts fell\nand revenue rose", copied)
    }
}
