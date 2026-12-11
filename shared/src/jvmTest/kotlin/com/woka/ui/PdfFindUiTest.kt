package com.woka.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import com.woka.core.data.FrameKind
import com.woka.core.data.ImageFrame
import com.woka.core.data.MediaItem
import com.woka.core.system.BundledNatives
import com.woka.feature.viewer.document.PAGE_POSITION_TAG
import com.woka.feature.viewer.document.PDF_FIND_BAR_TAG
import com.woka.feature.viewer.document.PDF_FIND_COUNT_TAG
import com.woka.feature.viewer.document.PDF_FIND_DONE_TAG
import com.woka.feature.viewer.document.PDF_FIND_FIELD_TAG
import com.woka.feature.viewer.document.PDF_HITS_TAG
import com.woka.feature.viewer.document.PDF_NO_TEXT_TAG
import com.woka.feature.viewer.shell.MediaViewerState
import com.woka.feature.viewer.shell.ViewerMedia
import com.woka.feature.viewer.shell.frames.FrameStripModel
import com.woka.support.PdfFixtures
import com.woka.support.VIEWER
import com.woka.support.ViewerUnderTest
import com.woka.support.onViewer
import com.woka.support.poster
import org.junit.Assume.assumeTrue
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** Long enough for the worker to open the document, draw it and read its pages' text. */
private const val READ_MS = 10_000L

private val pages = FrameStripModel(frames = (0 until 3).map { ImageFrame(it, FrameKind.Sequence) })

/**
 * Find in a PDF (R111-103), through the real worker (skipped where it is not built), on three A4
 * pages: "revenue" on pages 1 and 3, a picture with no text on page 2.
 */
@OptIn(ExperimentalTestApi::class)
class PdfFindUiTest {

    private val folder = Files.createTempDirectory("woka-pdf-find").toFile()
    private val fixtures = PdfFixtures(folder)

    @AfterTest
    fun deleteFixtures() {
        folder.deleteRecursively()
    }

    /** The reader on the three pages with find's bar open, once the page label is up. */
    private fun ComposeUiTest.find(): MediaViewerState {
        val program = runCatching { BundledNatives.executable("woka_pdf") }.getOrNull()
        assumeTrue("woka_pdf is not built for this machine: run natives/pdf/build.sh", program != null)
        val file = fixtures.words
        val state = MediaViewerState(file.absolutePath)
        setContent { ViewerUnderTest(state, listOf(MediaItem.Document(file)), ViewerMedia.Still(poster()), strip = pages) }
        waitUntil(timeoutMillis = READ_MS) { shows(PAGE_POSITION_TAG) }
        onNodeWithTag(VIEWER).performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.F) } }
        waitForIdle()
        return state
    }

    private fun ComposeUiTest.shows(tag: String) = onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

    private fun ComposeUiTest.counts(text: String) {
        waitUntil(timeoutMillis = READ_MS) { runCatching { onNodeWithTag(PDF_FIND_COUNT_TAG).assertTextEquals(text) }.isSuccess }
        onNodeWithTag(PDF_FIND_COUNT_TAG).assertTextEquals(text)
    }

    @Test
    fun `Ctrl+F opens the bar with the field focused, in the page label's place`() = onViewer(0) {
        val state = find()
        assertEquals(true, state.finding)
        onNodeWithTag(PDF_FIND_BAR_TAG).assertIsDisplayed()
        onNodeWithTag(PDF_FIND_FIELD_TAG).assertIsFocused()
        onNodeWithTag(PAGE_POSITION_TAG).assertDoesNotExist()
    }

    @Test
    fun `a word on pages 1 and 3 counts two, and Enter steps to page 3`() = onViewer(0) {
        val state = find()
        onNodeWithTag(PDF_FIND_FIELD_TAG).performTextInput("Revenue")
        counts("1 of 2")
        onNodeWithTag("${PDF_HITS_TAG}1").assertIsDisplayed()

        onNodeWithTag(PDF_FIND_FIELD_TAG).performKeyInput { pressKey(Key.Enter) }
        counts("2 of 2")
        waitUntil(timeoutMillis = READ_MS) { state.frameIndex == 2 }
        onNodeWithTag("${PDF_HITS_TAG}3").assertIsDisplayed()

        onNodeWithTag(PDF_FIND_FIELD_TAG).performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Enter) } }
        counts("1 of 2")
    }

    @Test
    fun `Esc closes the bar and its hits, and the label comes back`() = onViewer(0) {
        val state = find()
        onNodeWithTag(PDF_FIND_FIELD_TAG).performTextInput("revenue")
        counts("1 of 2")

        onNodeWithTag(PDF_FIND_FIELD_TAG).performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertFalse(state.finding)
        onNodeWithTag(PDF_FIND_BAR_TAG).assertDoesNotExist()
        onNodeWithTag("${PDF_HITS_TAG}1").assertDoesNotExist()
        onNodeWithTag(PAGE_POSITION_TAG).assertIsDisplayed()
    }

    @Test
    fun `a word on no page is not found, and Done closes the bar`() = onViewer(0) {
        val state = find()
        onNodeWithTag(PDF_FIND_FIELD_TAG).performTextInput("zebra")
        counts("Not found")

        onNodeWithTag(PDF_FIND_DONE_TAG).performClick()
        waitForIdle()
        assertFalse(state.finding)
    }

    @Test
    fun `a page with only a picture says it has no text`() = onViewer(0) {
        val state = find()
        state.frameIndex = 1
        waitUntil(timeoutMillis = READ_MS) { shows("${PDF_NO_TEXT_TAG}2") }
        onNodeWithTag("${PDF_NO_TEXT_TAG}2").assertIsDisplayed()
        onNodeWithTag("${PDF_NO_TEXT_TAG}1").assertDoesNotExist()
    }
}
