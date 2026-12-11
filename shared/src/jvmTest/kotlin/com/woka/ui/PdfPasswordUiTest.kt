package com.woka.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import com.woka.core.data.FrameKind
import com.woka.core.data.ImageFrame
import com.woka.core.data.MediaItem
import com.woka.core.data.WokaStorage
import com.woka.core.system.BundledNatives
import com.woka.feature.viewer.document.PAGE_SHEET_TAG
import com.woka.feature.viewer.document.PDF_LOCK_ERROR_TAG
import com.woka.feature.viewer.document.PDF_LOCK_TAG
import com.woka.feature.viewer.document.PDF_OPEN_TAG
import com.woka.feature.viewer.document.PDF_PASSWORD_TAG
import com.woka.feature.viewer.document.pagesAcrossFor
import com.woka.feature.viewer.image.StillPreview
import com.woka.feature.viewer.shell.MediaViewerState
import com.woka.feature.viewer.shell.ViewerMedia
import com.woka.feature.viewer.shell.frames.FrameStripModel
import com.woka.support.PDF_FIXTURE_PASSWORD
import com.woka.support.PdfFixtures
import com.woka.support.ViewerUnderTest
import com.woka.support.onViewer
import com.woka.support.poster
import org.junit.Assume.assumeTrue
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Long enough for the worker to open the document and draw what is on screen. */
private const val DRAW_MS = 10_000L

/**
 * A protected PDF in the viewer (R111-102), through the real worker (skipped where it is not
 * built): the form asks, a wrong password says so, the right one opens the pages and is kept, and
 * nothing drawn from the file reaches the disk.
 */
@OptIn(ExperimentalTestApi::class)
class PdfPasswordUiTest {

    private val folder = Files.createTempDirectory("woka-pdf-password").toFile()
    private val fixtures = PdfFixtures(folder)
    private val locked = MediaItem.Document(fixtures.locked)
    private val plain = MediaItem.Document(fixtures.plain)

    @AfterTest
    fun deleteFixtures() {
        folder.deleteRecursively()
    }

    private fun ComposeUiTest.read(): MediaViewerState {
        val program = runCatching { BundledNatives.executable("woka_pdf") }.getOrNull()
        assumeTrue("woka_pdf is not built for this machine: run natives/pdf/build.sh", program != null)
        val state = MediaViewerState(locked.file.absolutePath)
        val strip = FrameStripModel(frames = listOf(ImageFrame(0, FrameKind.Sequence)))
        setContent { ViewerUnderTest(state, listOf(locked, plain), ViewerMedia.Still(poster()), strip = strip) }
        waitUntil(timeoutMillis = DRAW_MS) { onAllNodesWithTag(PDF_LOCK_TAG).fetchSemanticsNodes().isNotEmpty() }
        return state
    }

    private fun ComposeUiTest.shows(tag: String) = onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

    private fun ComposeUiTest.unlock() {
        onNodeWithTag(PDF_PASSWORD_TAG).performTextInput(PDF_FIXTURE_PASSWORD)
        onNodeWithTag(PDF_PASSWORD_TAG).performKeyInput { pressKey(Key.Enter) }
        waitUntil(timeoutMillis = DRAW_MS) { shows("${PAGE_SHEET_TAG}1") }
    }

    @Test
    fun `a protected PDF asks for its password and has nothing to size`() = onViewer(0) {
        val state = read()
        onNodeWithText("“locked.pdf” is protected").assertExists()
        assertTrue(state.documentLocked)
        assertNull(pagesAcrossFor(state, locked), "no Pages across while it is locked")
        onNodeWithTag(PDF_OPEN_TAG).assertIsNotEnabled()
        assertFalse(shows("${PAGE_SHEET_TAG}1"))
    }

    @Test
    fun `a wrong password says so and the right one opens the pages`() = onViewer(0) {
        val state = read()
        onNodeWithTag(PDF_PASSWORD_TAG).performTextInput("not it")
        onNodeWithTag(PDF_OPEN_TAG).performClick()
        waitUntil(timeoutMillis = DRAW_MS) { shows(PDF_LOCK_ERROR_TAG) }
        assertFalse(shows("${PAGE_SHEET_TAG}1"))
        onNodeWithTag(PDF_PASSWORD_TAG).performTextClearance()
        assertFalse(shows(PDF_LOCK_ERROR_TAG), "a change to the field clears the error")
        unlock()
        assertFalse(shows(PDF_LOCK_TAG))
        assertFalse(state.documentLocked)
    }

    @Test
    fun `the password is kept when the viewer comes back to the file`() = onViewer(0) {
        val state = read()
        unlock()
        state.currentId = plain.file.absolutePath
        waitUntil(timeoutMillis = DRAW_MS) { !shows("${PAGE_SHEET_TAG}1") || shows("${PAGE_SHEET_TAG}2") }
        state.currentId = locked.file.absolutePath
        waitUntil(timeoutMillis = DRAW_MS) { shows("${PAGE_SHEET_TAG}1") }
        assertFalse(shows(PDF_LOCK_TAG))
    }

    @Test
    fun `nothing drawn from it is written to disk`() = onViewer(0) {
        read()
        unlock()
        StillPreview.load(locked.file)
        assertFalse(WokaStorage.thumbnailFile(locked.file, 0).isFile, "a protected page in the cache folder")
        StillPreview.load(plain.file)
        assertTrue(WokaStorage.thumbnailFile(plain.file, 0).isFile, "the plain file's preview, as before")
    }
}
