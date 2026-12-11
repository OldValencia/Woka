package com.woka.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import com.woka.core.data.FrameKind
import com.woka.core.data.ImageFrame
import com.woka.core.data.MediaItem
import com.woka.core.system.BundledNatives
import com.woka.feature.viewer.document.PAGE_POSITION_TAG
import com.woka.feature.viewer.document.PAGE_SHEET_TAG
import com.woka.feature.viewer.document.PDF_LINK_HINT_TAG
import com.woka.feature.viewer.shell.MediaViewerState
import com.woka.feature.viewer.shell.ViewerMedia
import com.woka.feature.viewer.shell.frames.FrameStripModel
import com.woka.support.FILE_URI
import com.woka.support.LINK_URI
import com.woka.support.PdfLinkFixtures
import com.woka.support.ViewerUnderTest
import com.woka.support.WORDS_READ_MS
import com.woka.support.onViewer
import com.woka.support.pointOnPage1
import com.woka.support.poster
import org.junit.Assume.assumeTrue
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Inside "See page 3", "example.com" and "calc", in points on page 1, y down. */
private val PAGE_LINK = Offset(100f, 235f)
private val WEB_LINK = Offset(120f, 335f)
private val FILE_LINK = Offset(80f, 435f)

private val pages = FrameStripModel(frames = (0 until 3).map { ImageFrame(it, FrameKind.Sequence) })

/** Following a PDF's links (R111-130), through the real worker (skipped where it is not built). */
@OptIn(ExperimentalTestApi::class)
class PdfLinksUiTest {

    private val folder = Files.createTempDirectory("woka-pdf-links").toFile()
    private val fixtures = PdfLinkFixtures(folder)

    @AfterTest
    fun deleteFixtures() {
        folder.deleteRecursively()
    }

    /** [PdfLinkFixtures.links] in the viewer, hovered over [at] until the links are read and its hint shows. */
    private fun ComposeUiTest.hovering(at: Offset): MediaViewerState {
        val program = runCatching { BundledNatives.executable("woka_pdf") }.getOrNull()
        assumeTrue("woka_pdf is not built for this machine: run natives/pdf/build.sh", program != null)
        val file = fixtures.links
        val state = MediaViewerState(file.absolutePath)
        setContent { ViewerUnderTest(state, listOf(MediaItem.Document(file)), ViewerMedia.Still(poster()), strip = pages) }
        waitUntil(timeoutMillis = WORDS_READ_MS) { onAllNodesWithTag(PAGE_POSITION_TAG).fetchSemanticsNodes().isNotEmpty() }
        waitUntil(timeoutMillis = WORDS_READ_MS) {
            onNodeWithTag("${PAGE_SHEET_TAG}1").performMouseInput { moveTo(pointOnPage1(at) + Offset(wiggle(), 0f)) }
            waitForIdle()
            onAllNodesWithTag(PDF_LINK_HINT_TAG).fetchSemanticsNodes().isNotEmpty()
        }
        return state
    }

    private var nudge = 0f

    /** A pixel sideways, one way then the other, so each try is a move. */
    private fun wiggle(): Float {
        nudge = if (nudge > 0f) -1f else 1f
        return nudge
    }

    @Test
    fun `hovering a web link shows where it goes`() = onViewer(0) {
        hovering(WEB_LINK)
        onNodeWithTag(PDF_LINK_HINT_TAG).assertTextEquals(LINK_URI)
    }

    @Test
    fun `a click on a link to a page scrolls to that page`() = onViewer(0) {
        hovering(PAGE_LINK)
        onNodeWithTag(PDF_LINK_HINT_TAG).assertTextEquals("Page 3")
        onNodeWithTag("${PAGE_SHEET_TAG}1").performMouseInput { click(pointOnPage1(PAGE_LINK)) }
        waitUntil(timeoutMillis = WORDS_READ_MS) { onAllNodesWithText("Page 3 of 3").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `a click on a web link opens it in the browser`() = onViewer(0) {
        val state = hovering(WEB_LINK)
        val opened = mutableListOf<String>()
        state.browse = { opened += it }
        onNodeWithTag("${PAGE_SHEET_TAG}1").performMouseInput { click(pointOnPage1(WEB_LINK)) }
        waitForIdle()
        assertEquals(listOf(LINK_URI), opened)
    }

    @Test
    fun `a link to a file is not a link`() = onViewer(0) {
        val state = hovering(WEB_LINK)
        val opened = mutableListOf<String>()
        state.browse = { opened += it }
        onNodeWithTag("${PAGE_SHEET_TAG}1").performMouseInput { moveTo(pointOnPage1(FILE_LINK)) }
        waitForIdle()
        onNodeWithTag(PDF_LINK_HINT_TAG).assertDoesNotExist()
        onNodeWithTag("${PAGE_SHEET_TAG}1").performMouseInput { click(pointOnPage1(FILE_LINK)) }
        waitForIdle()
        assertEquals(emptyList(), opened, "not $FILE_URI")
    }

    @Test
    fun `a drag from a link's text selects it`() = onViewer(0) {
        val state = hovering(PAGE_LINK)
        val start = pointOnPage1(Offset(62f, 235f))
        val end = pointOnPage1(Offset(150f, 235f))
        onNodeWithTag("${PAGE_SHEET_TAG}1").performMouseInput {
            moveTo(start)
            press()
            repeat(6) { step -> moveTo(start + (end - start) * ((step + 1) / 6f)) }
            release()
        }
        waitForIdle()
        assertTrue(state.selectedText.orEmpty().startsWith("See page"), "selected: ${state.selectedText}")
    }
}
