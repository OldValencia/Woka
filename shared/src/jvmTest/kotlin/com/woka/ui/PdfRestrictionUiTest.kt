package com.woka.ui

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.woka.core.data.FrameKind
import com.woka.core.data.ImageFrame
import com.woka.core.data.MediaItem
import com.woka.core.pdf.PdfRestriction
import com.woka.core.system.BundledNatives
import com.woka.feature.viewer.document.PDF_CONTENTS_PANEL_TAG
import com.woka.feature.viewer.document.PAGE_SHEET_TAG
import com.woka.feature.viewer.document.RESTRICTION_NOTICE_TAG
import com.woka.feature.viewer.document.RESTRICTION_OK_TAG
import com.woka.feature.viewer.document.restrictionNotice
import com.woka.feature.viewer.shell.MediaViewerState
import com.woka.feature.viewer.shell.ViewerMedia
import com.woka.feature.viewer.shell.frames.FrameStripModel
import com.woka.support.PdfFixtures
import com.woka.support.ViewerUnderTest
import com.woka.support.onViewer
import com.woka.support.poster
import org.junit.Assume.assumeTrue
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Long enough for the worker to open the document and draw what is on screen. */
private const val DRAW_MS = 10_000L

private const val ALL_THREE = "The owner of this PDF restricted printing, copying text and changes. " +
    "Woka shows it fully and does not enforce these restrictions."

/**
 * A PDF whose owner restricted it (R111-128), through the real worker (skipped where it is not
 * built): it opens in full, and a notice over its pages says what was restricted until `OK`.
 */
@OptIn(ExperimentalTestApi::class)
class PdfRestrictionUiTest {

    private val folder = Files.createTempDirectory("woka-pdf-restriction").toFile()
    private val fixtures = PdfFixtures(folder)

    @AfterTest
    fun deleteFixtures() {
        folder.deleteRecursively()
    }

    /** [file] in the viewer, once its first page is drawn; the viewer's state. */
    private fun ComposeUiTest.read(file: File): MediaViewerState {
        val program = runCatching { BundledNatives.executable("woka_pdf") }.getOrNull()
        assumeTrue("woka_pdf is not built for this machine: run natives/pdf/build.sh", program != null)
        val item = MediaItem.Document(file)
        val state = MediaViewerState(file.absolutePath)
        val strip = FrameStripModel(frames = listOf(ImageFrame(0, FrameKind.Sequence)))
        setContent { ViewerUnderTest(state, listOf(item), ViewerMedia.Still(poster()), strip = strip) }
        waitUntil(timeoutMillis = DRAW_MS) { shows("${PAGE_SHEET_TAG}1") }
        return state
    }

    private fun ComposeUiTest.shows(tag: String) = onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun `a restricted PDF opens with the notice naming what was restricted`() = onViewer(0) {
        read(fixtures.restricted)
        waitUntil(timeoutMillis = DRAW_MS) { shows(RESTRICTION_NOTICE_TAG) }

        onNodeWithTag(RESTRICTION_NOTICE_TAG).assertIsDisplayed()
        onNodeWithText(ALL_THREE).assertIsDisplayed()
    }

    @Test
    fun `OK hides the notice`() = onViewer(0) {
        read(fixtures.restricted)
        waitUntil(timeoutMillis = DRAW_MS) { shows(RESTRICTION_NOTICE_TAG) }
        onNodeWithTag(RESTRICTION_OK_TAG).performClick()
        waitForIdle()

        onNodeWithTag(RESTRICTION_NOTICE_TAG).assertDoesNotExist()
        onNodeWithTag("${PAGE_SHEET_TAG}1").assertIsDisplayed()
    }

    @Test
    fun `with Contents open the notice sits right of the panel, not over it`() = onViewer(0) {
        val state = read(fixtures.restricted)
        waitUntil(timeoutMillis = DRAW_MS) { shows(RESTRICTION_NOTICE_TAG) }
        state.contents = true
        waitForIdle()

        val panel = onNodeWithTag(PDF_CONTENTS_PANEL_TAG).fetchSemanticsNode().boundsInRoot
        val notice = onNodeWithTag(RESTRICTION_NOTICE_TAG).fetchSemanticsNode().boundsInRoot
        assertTrue(notice.left >= panel.right, "notice from ${notice.left}, panel to ${panel.right}")
    }

    @Test
    fun `a PDF nobody restricted shows no notice`() = onViewer(0) {
        read(fixtures.plain)
        waitForIdle()

        onNodeWithTag(RESTRICTION_NOTICE_TAG).assertDoesNotExist()
    }

    @Test
    fun `the notice names only what was restricted`() {
        assertEquals(ALL_THREE, restrictionNotice(PdfRestriction.entries.toSet()))
        assertEquals(
            "The owner of this PDF restricted copying text and changes. " +
                "Woka shows it fully and does not enforce these restrictions.",
            restrictionNotice(setOf(PdfRestriction.Changes, PdfRestriction.CopyingText))
        )
        assertEquals(
            "The owner of this PDF restricted printing. Woka shows it fully and does not enforce this restriction.",
            restrictionNotice(setOf(PdfRestriction.Printing))
        )
    }
}
