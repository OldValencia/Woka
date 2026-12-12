package com.woka.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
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
import com.woka.feature.viewer.document.PDF_BACK_CLOSE_TAG
import com.woka.feature.viewer.document.PDF_BACK_GO_TAG
import com.woka.feature.viewer.document.PDF_BACK_NOTICE_TAG
import com.woka.feature.viewer.document.PDF_LINK_HINT_TAG
import com.woka.feature.viewer.document.PDF_TOC_ROW_TAG
import com.woka.feature.viewer.shell.MediaViewerState
import com.woka.feature.viewer.shell.ViewerMedia
import com.woka.feature.viewer.shell.frames.FrameStripModel
import com.woka.support.PdfFixtures
import com.woka.support.PdfLinkFixtures
import com.woka.support.VIEWER
import com.woka.support.ViewerUnderTest
import com.woka.support.WORDS_READ_MS
import com.woka.support.onViewer
import com.woka.support.pointOnPage1
import com.woka.support.poster
import org.junit.Assume.assumeTrue
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Inside "See page 3", in points on page 1, y down (`PdfLinksUiTest`). */
private val PAGE_LINK = Offset(100f, 235f)

private val pages = FrameStripModel(frames = (0 until 3).map { ImageFrame(it, FrameKind.Sequence) })

/** The way back after a jump (R111-134), through the real worker (skipped where it is not built). */
@OptIn(ExperimentalTestApi::class)
class PdfBackUiTest {

    private val folder = Files.createTempDirectory("woka-pdf-back").toFile()

    @AfterTest
    fun deleteFixtures() {
        folder.deleteRecursively()
    }

    /** [files] in the viewer, the last one shown, once its pages are up. */
    private fun ComposeUiTest.reading(vararg files: File): MediaViewerState {
        val program = runCatching { BundledNatives.executable("woka_pdf") }.getOrNull()
        assumeTrue("woka_pdf is not built for this machine: run natives/pdf/build.sh", program != null)
        val state = MediaViewerState(files.last().absolutePath)
        setContent { ViewerUnderTest(state, files.map { MediaItem.Document(it) }, ViewerMedia.Still(poster()), strip = pages) }
        waitUntil(timeoutMillis = WORDS_READ_MS) { onAllNodesWithTag(PAGE_POSITION_TAG).fetchSemanticsNodes().isNotEmpty() }
        return state
    }

    private fun ComposeUiTest.followPageLink() {
        var nudge = 1f
        waitUntil(timeoutMillis = WORDS_READ_MS) {
            nudge = -nudge
            onNodeWithTag("${PAGE_SHEET_TAG}1").performMouseInput { moveTo(pointOnPage1(PAGE_LINK) + Offset(nudge, 0f)) }
            waitForIdle()
            onAllNodesWithTag(PDF_LINK_HINT_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag("${PAGE_SHEET_TAG}1").performMouseInput { click(pointOnPage1(PAGE_LINK)) }
        waitUntil(timeoutMillis = WORDS_READ_MS) { onAllNodesWithText("Page 3 of 3").fetchSemanticsNodes().isNotEmpty() }
    }

    private fun ComposeUiTest.altLeft() {
        onNodeWithTag(VIEWER).performKeyInput { withKeyDown(Key.AltLeft) { pressKey(Key.DirectionLeft) } }
        waitForIdle()
    }

    private fun ComposeUiTest.noticeGone() = onNodeWithTag(PDF_BACK_NOTICE_TAG).assertDoesNotExist()

    @Test
    fun `a followed link offers the way back, and its click goes back`() = onViewer(0) {
        reading(PdfLinkFixtures(folder).links)
        noticeGone()
        followPageLink()
        onNodeWithTag(PDF_BACK_GO_TAG).assertTextContains("Back to page 1", substring = true)
        onNodeWithTag(PDF_BACK_GO_TAG).performClick()
        waitUntil(timeoutMillis = WORDS_READ_MS) { onAllNodesWithText("Page 1 of 3").fetchSemanticsNodes().isNotEmpty() }
        noticeGone()
    }

    @Test
    fun `Alt+Left goes back, and the cross only closes the notice`() = onViewer(0) {
        reading(PdfLinkFixtures(folder).links)
        followPageLink()
        altLeft()
        waitUntil(timeoutMillis = WORDS_READ_MS) { onAllNodesWithText("Page 1 of 3").fetchSemanticsNodes().isNotEmpty() }
        noticeGone()
        followPageLink()
        onNodeWithTag(PDF_BACK_CLOSE_TAG).performClick()
        waitForIdle()
        noticeGone()
        onAllNodesWithText("Page 3 of 3").fetchSemanticsNodes().let { assert(it.isNotEmpty()) { "the × does not scroll" } }
    }

    @Test
    fun `a Contents entry offers the way back too`() = onViewer(0) {
        val state = reading(PdfLinkFixtures(folder).outlined)
        runOnIdle { state.contents = true }
        waitUntil(timeoutMillis = WORDS_READ_MS) { onAllNodesWithTag("${PDF_TOC_ROW_TAG}3").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithTag("${PDF_TOC_ROW_TAG}3").performClick()
        waitUntil(timeoutMillis = WORDS_READ_MS) { onAllNodesWithTag(PDF_BACK_NOTICE_TAG).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithTag(PDF_BACK_GO_TAG).assertTextContains("Back to page 1", substring = true)
    }

    @Test
    fun `with no way back Alt+Left changes file as before`() = onViewer(0) {
        val first = PdfFixtures(folder).words
        val state = reading(first, PdfLinkFixtures(folder).links)
        noticeGone()
        altLeft()
        waitUntil(timeoutMillis = WORDS_READ_MS) { state.currentId == first.absolutePath }
        assertEquals(first.absolutePath, state.currentId)
    }
}
