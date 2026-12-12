package com.woka.ui

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import com.woka.core.system.BundledNatives
import com.woka.feature.viewer.document.DocumentOpening
import com.woka.feature.viewer.document.PDF_PRESENT_BAR_TAG
import com.woka.feature.viewer.document.PDF_PRESENT_EXIT_TAG
import com.woka.feature.viewer.document.PDF_PRESENT_NEXT_TAG
import com.woka.feature.viewer.document.PDF_PRESENT_TAG
import com.woka.feature.viewer.document.PageBitmaps
import com.woka.feature.viewer.document.PresentationContent
import com.woka.feature.viewer.document.PresentationZoom
import com.woka.feature.viewer.shell.MediaViewerState
import com.woka.feature.viewer.shell.documentKey
import com.woka.support.LONG_PAGES
import com.woka.support.PdfFixtures
import com.woka.support.onViewer
import com.woka.support.presentationMarks
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.koin.core.context.GlobalContext
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A presentation (R111-133), through the real worker (skipped where it is not built), on the forty
 * pages of `PdfFixtures.long`: [PresentationContent] in the test's window, not a window of its own.
 * The Present button is `PagesAcrossUiTest`'s.
 */
@OptIn(ExperimentalTestApi::class)
class PdfPresentationUiTest {

    private val folder = Files.createTempDirectory("woka-pdf-present").toFile()
    private val fixtures = PdfFixtures(folder)
    private var page by mutableStateOf(0)
    private var exited: Int? = null

    @AfterTest
    fun deleteFixtures() {
        folder.deleteRecursively()
    }

    private fun ComposeUiTest.present(start: Int) {
        val program = runCatching { BundledNatives.executable("woka_pdf") }.getOrNull()
        assumeTrue("woka_pdf is not built for this machine: run natives/pdf/build.sh", program != null)
        val bitmaps: PageBitmaps = GlobalContext.get().get()
        val sizes = (runBlocking { bitmaps.opening(fixtures.long) } as DocumentOpening.Pages).sizes
        page = start
        val marks = presentationMarks()
        setContent {
            PresentationContent(fixtures.long, sizes, page, bitmaps, marks, PresentationZoom(), onPage = { page = it }, onExit = { exited = page })
        }
        waitForIdle()
    }

    @Test
    fun `it opens on the page given, and a click and the next button turn`() = onViewer(0) {
        present(3)
        onNodeWithText("4 / $LONG_PAGES").assertExists()
        onNodeWithTag(PDF_PRESENT_TAG).performMouseInput { click(center) }
        waitForIdle()
        assertEquals(4, page)
        onNodeWithTag(PDF_PRESENT_NEXT_TAG).performClick()
        waitForIdle()
        assertEquals(5, page)
        onNodeWithText("6 / $LONG_PAGES").assertExists()
    }

    @Test
    fun `on the last page next is disabled, and Exit leaves on the page shown`() = onViewer(0) {
        present(LONG_PAGES - 1)
        onNodeWithTag(PDF_PRESENT_NEXT_TAG).assertIsNotEnabled()
        onNodeWithTag(PDF_PRESENT_EXIT_TAG).performClick()
        waitForIdle()
        assertEquals(LONG_PAGES - 1, exited)
    }

    @Test
    fun `the controls go after 2,5 s of stillness and come back on a move`() = onViewer(0) {
        present(0)
        mainClock.autoAdvance = false
        onNodeWithTag(PDF_PRESENT_BAR_TAG).assertExists()
        mainClock.advanceTimeBy(3_000)
        onAllNodesWithTag(PDF_PRESENT_BAR_TAG).fetchSemanticsNodes().let { assertTrue(it.isEmpty(), "gone after stillness") }
        // The first event of a pointer coming in is Enter; a move after it is a Move.
        onNodeWithTag(PDF_PRESENT_TAG).performMouseInput {
            moveTo(center)
            moveBy(Offset(10f, 0f))
        }
        mainClock.advanceTimeBy(500)
        onNodeWithTag(PDF_PRESENT_BAR_TAG).assertExists()
    }

    @Test
    fun `F5 on a PDF's pages starts a presentation`() = onViewer(0) {
        val state = MediaViewerState("a.pdf")
        state.findable = true
        val focus = FocusRequester()
        setContent {
            Box(Modifier.size(100.dp).testTag("keys").focusRequester(focus).focusable().onPreviewKeyEvent { documentKey(state, it) })
        }
        runOnIdle { focus.requestFocus() }
        onNodeWithTag("keys").performKeyInput { pressKey(Key.F5) }
        waitForIdle()
        assertTrue(state.presenting)
    }
}
