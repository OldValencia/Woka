package com.woka.ui

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.woka.core.data.FrameKind
import com.woka.core.data.ImageFrame
import com.woka.core.data.MediaItem
import com.woka.core.system.BundledNatives
import com.woka.feature.viewer.document.PAGE_POSITION_TAG
import com.woka.feature.viewer.document.PAGE_SHEET_TAG
import com.woka.feature.viewer.document.PDF_CONTENTS_PANEL_TAG
import com.woka.feature.viewer.document.PDF_TOC_ROW_TAG
import com.woka.feature.viewer.shell.MediaViewerState
import com.woka.feature.viewer.shell.ViewerMedia
import com.woka.feature.viewer.shell.frames.FrameStripModel
import com.woka.support.PdfFixtures
import com.woka.support.PdfLinkFixtures
import com.woka.support.ViewerUnderTest
import com.woka.support.WORDS_READ_MS
import com.woka.support.onViewer
import com.woka.support.poster
import org.junit.Assume.assumeTrue
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test

/** How far right the pages move for the panel at least, in px: the left inset grows by 200 dp. */
private const val MOVED_RIGHT = 50f

private val pages = FrameStripModel(frames = (0 until 3).map { ImageFrame(it, FrameKind.Sequence) })

/** Contents, a PDF's outline (R111-131), through the real worker (skipped where it is not built). */
@OptIn(ExperimentalTestApi::class)
class PdfContentsUiTest {

    private val folder = Files.createTempDirectory("woka-pdf-contents").toFile()

    @AfterTest
    fun deleteFixtures() {
        folder.deleteRecursively()
    }

    /**
     * [file] in the viewer, then [next] after it, with Contents opened as the pill's button opens it
     * (`PagesAcrossUiTest`). The first page's left edge before it opened is [sheetLeft].
     */
    private fun ComposeUiTest.contentsOf(file: File, next: File = file): MediaViewerState {
        val program = runCatching { BundledNatives.executable("woka_pdf") }.getOrNull()
        assumeTrue("woka_pdf is not built for this machine: run natives/pdf/build.sh", program != null)
        val state = MediaViewerState(file.absolutePath)
        val items = listOf(file, next).distinct().map { MediaItem.Document(it) }
        setContent { ViewerUnderTest(state, items, ViewerMedia.Still(poster()), strip = pages) }
        waitUntil(timeoutMillis = WORDS_READ_MS) { onAllNodesWithTag(PAGE_POSITION_TAG).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithContentDescription("Frame 1").assertIsDisplayed()
        waitForIdle()
        sheetLeft = onNodeWithTag("${PAGE_SHEET_TAG}1").fetchSemanticsNode().boundsInRoot.left
        runOnIdle { state.contents = true }
        return state
    }

    private var sheetLeft = 0f

    private fun ComposeUiTest.waitForRow(n: Int) {
        waitUntil(timeoutMillis = WORDS_READ_MS) { onAllNodesWithTag("$PDF_TOC_ROW_TAG$n").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `Contents lists the outline in place of the strip, and its close brings the strip back`() = onViewer(0) {
        val state = contentsOf(PdfLinkFixtures(folder).outlined)
        waitForRow(2)
        assert(state.hasContents) { "an outline offers Contents" }
        onNodeWithText("Summary").assertIsDisplayed()
        onNodeWithText("Details").assertIsDisplayed()
        onNodeWithText("Costs").assertDoesNotExist()
        onAllNodesWithContentDescription("Frame 1").fetchSemanticsNodes().let { assert(it.isEmpty()) { "the strip stands aside" } }
        val panel = onNodeWithTag(PDF_CONTENTS_PANEL_TAG).fetchSemanticsNode().boundsInRoot
        waitUntil(timeoutMillis = WORDS_READ_MS) {
            val left = onNodeWithTag("${PAGE_SHEET_TAG}1").fetchSemanticsNode().boundsInRoot.left
            left > panel.right && left > sheetLeft + MOVED_RIGHT
        }
        onNodeWithContentDescription("Close Contents").performClick()
        waitForIdle()
        onAllNodesWithTag("${PDF_TOC_ROW_TAG}1").fetchSemanticsNodes().let { assert(it.isEmpty()) { "the panel closed" } }
        onNodeWithContentDescription("Frame 1").assertIsDisplayed()
    }

    @Test
    fun `the entry for page 1 is current, and a click on another scrolls to it`() = onViewer(0) {
        contentsOf(PdfLinkFixtures(folder).outlined)
        waitForRow(2)
        onNodeWithTag("${PDF_TOC_ROW_TAG}1").assertIsSelected()
        onNodeWithTag("${PDF_TOC_ROW_TAG}2").assertIsNotSelected()
        onNodeWithTag("${PDF_TOC_ROW_TAG}2").performClick()
        waitUntil(timeoutMillis = WORDS_READ_MS) { onAllNodesWithText("Page 3 of 3").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithTag(PAGE_POSITION_TAG).assertTextEquals("Page 3 of 3")
        // "Costs" is page 3's entry, folded under "Details": its shown parent is marked (1.1.2).
        waitUntil(timeoutMillis = WORDS_READ_MS) { runCatching { onNodeWithTag("${PDF_TOC_ROW_TAG}2").assertIsSelected() }.isSuccess }
        onNodeWithTag("${PDF_TOC_ROW_TAG}1").assertIsNotSelected()
    }

    @Test
    fun `another file opens with Contents closed`() = onViewer(0) {
        val next = PdfFixtures(folder).words
        val state = contentsOf(PdfLinkFixtures(folder).outlined, next)
        waitForRow(2)
        runOnIdle { state.currentId = next.absolutePath }
        waitUntil(timeoutMillis = WORDS_READ_MS) { !state.contents }
    }

    @Test
    fun `a PDF without an outline says it has no contents`() = onViewer(0) {
        val state = contentsOf(PdfFixtures(folder).words)
        waitUntil(timeoutMillis = WORDS_READ_MS) { onAllNodesWithText("This PDF has no contents.").fetchSemanticsNodes().isNotEmpty() }
        assert(!state.hasContents) { "no outline, no Contents in the pill" }
    }
}
