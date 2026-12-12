package com.woka.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import com.woka.core.data.FrameKind
import com.woka.core.data.ImageFrame
import com.woka.core.data.MediaItem
import com.woka.core.system.BundledNatives
import com.woka.feature.viewer.document.PAGE_POSITION_TAG
import com.woka.feature.viewer.document.PAGE_SHEET_TAG
import com.woka.feature.viewer.document.PDF_TOC_FOLD_TAG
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
import com.woka.support.poster
import org.junit.Assume.assumeTrue
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

private val pages = FrameStripModel(frames = (0 until 3).map { ImageFrame(it, FrameKind.Sequence) })

/**
 * Contents that fold, and its keys (1.1.2), through the real worker (skipped where it is not built).
 * The outline (`PdfLinkFixtures.outlined`): 1 Summary, 2 Details, and 3 Costs under Details.
 */
@OptIn(ExperimentalTestApi::class)
class PdfContentsKeysUiTest {

    private val folder = Files.createTempDirectory("woka-pdf-contents-keys").toFile()

    @AfterTest
    fun deleteFixtures() {
        folder.deleteRecursively()
    }

    /** The outlined PDF in the viewer, [next] after it, with Contents open on page 1. */
    private fun ComposeUiTest.contentsOpen(next: File? = null): Pair<MediaViewerState, File> {
        val program = runCatching { BundledNatives.executable("woka_pdf") }.getOrNull()
        assumeTrue("woka_pdf is not built for this machine: run natives/pdf/build.sh", program != null)
        val file = PdfLinkFixtures(folder).outlined
        val state = MediaViewerState(file.absolutePath)
        val items = listOfNotNull(file, next).map { MediaItem.Document(it) }
        setContent { ViewerUnderTest(state, items, ViewerMedia.Still(poster()), strip = pages) }
        waitUntil(timeoutMillis = WORDS_READ_MS) { onAllNodesWithTag(PAGE_POSITION_TAG).fetchSemanticsNodes().isNotEmpty() }
        runOnIdle { state.contents = true }
        waitUntil(timeoutMillis = WORDS_READ_MS) { shows(2) }
        return state to file
    }

    private fun ComposeUiTest.shows(row: Int) = onAllNodesWithTag("$PDF_TOC_ROW_TAG$row").fetchSemanticsNodes().isNotEmpty()

    private fun ComposeUiTest.press(keys: List<Key>) {
        keys.forEach { key -> onNodeWithTag(VIEWER).performKeyInput { pressKey(key) } }
        waitForIdle()
    }

    @Test
    fun `Contents opens with the top level only and the keys walk and fold it`() = onViewer(0) {
        val (state, file) = contentsOpen()
        assert(!shows(3)) { "Costs is folded under Details" }
        press(listOf(Key.DirectionDown, Key.DirectionRight))
        assert(shows(3)) { "→ unfolds Details" }
        press(listOf(Key.DirectionRight, Key.Enter))
        waitUntil(timeoutMillis = WORDS_READ_MS) { onAllNodesWithText("Page 3 of 3").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(file.absolutePath, state.currentId, "the arrows stayed in Contents")
        onNodeWithTag("${PDF_TOC_ROW_TAG}3").assertIsSelected()
        press(listOf(Key.DirectionLeft, Key.DirectionLeft))
        assert(!shows(3)) { "← steps out to Details, then folds it" }
        onNodeWithTag("${PDF_TOC_ROW_TAG}2").assertIsSelected()
        press(listOf(Key.Escape))
        assert(!state.contents) { "Esc closes Contents" }
    }

    @Test
    fun `what the reader unfolds stays when Contents opens again`() = onViewer(0) {
        val (state, _) = contentsOpen()
        onNodeWithTag("${PDF_TOC_FOLD_TAG}2").performClick()
        waitForIdle()
        assert(shows(3)) { "the chevron unfolds Details" }
        runOnIdle { state.contents = false }
        runOnIdle { state.contents = true }
        waitUntil(timeoutMillis = WORDS_READ_MS) { shows(2) }
        assert(shows(3)) { "Details is still unfolded" }
    }

    @Test
    fun `a click on the pages gives the arrows back to the viewer`() = onViewer(0) {
        val next = PdfFixtures(folder).words
        val (state, _) = contentsOpen(next)
        onNodeWithTag("${PAGE_SHEET_TAG}1").performClick()
        press(listOf(Key.DirectionRight))
        waitUntil(timeoutMillis = WORDS_READ_MS) { state.currentId == next.absolutePath }
    }

    @Test
    fun `the entry picked is marked, not the last one on its page`() = onViewer(0) {
        contentsOpen()
        onNodeWithTag("${PDF_TOC_FOLD_TAG}2").performClick()
        waitUntil(timeoutMillis = WORDS_READ_MS) { shows(3) }
        onNodeWithTag("${PDF_TOC_ROW_TAG}2").performClick()
        waitUntil(timeoutMillis = WORDS_READ_MS) { onAllNodesWithText("Page 3 of 3").fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        // Details and Costs are both on page 3: the page alone would mark Costs, the last.
        onNodeWithTag("${PDF_TOC_ROW_TAG}2").assertIsSelected()
        onNodeWithTag("${PDF_TOC_ROW_TAG}3").assertIsNotSelected()
    }
}
