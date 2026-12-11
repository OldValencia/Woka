package com.woka.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.ScrollWheel
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import com.woka.core.data.FrameKind
import com.woka.core.data.ImageFrame
import com.woka.core.data.MediaItem
import com.woka.core.data.ReadingPosition
import com.woka.core.data.SettingsRepository
import com.woka.core.system.BundledNatives
import com.woka.feature.viewer.document.DOCUMENT_STAGE_TAG
import com.woka.feature.viewer.document.PAGE_POSITION_TAG
import com.woka.feature.viewer.shell.MediaViewerState
import com.woka.feature.viewer.shell.ViewerMedia
import com.woka.feature.viewer.shell.frames.FrameStripModel
import com.woka.support.LONG_PAGES
import com.woka.support.PdfFixtures
import com.woka.support.VIEWER
import com.woka.support.ViewerUnderTest
import com.woka.support.onViewer
import com.woka.support.poster
import org.junit.Assume.assumeTrue
import org.koin.core.context.GlobalContext
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Long enough for the worker to open the document and draw the first rows. */
private const val OPEN_MS = 10_000L

private val pages = FrameStripModel(frames = (0 until LONG_PAGES).map { ImageFrame(it, FrameKind.Sequence) })

/**
 * A PDF read as a scroll of pages (R111-120), through the real worker (skipped where it is not
 * built), on forty A4 pages: the label, the strip and the keys follow the row in view, and the
 * position is kept per file.
 */
@OptIn(ExperimentalTestApi::class)
class PdfScrollUiTest {

    private val folder = Files.createTempDirectory("woka-pdf-scroll").toFile()
    private val fixtures = PdfFixtures(folder)

    @AfterTest
    fun deleteFixtures() {
        folder.deleteRecursively()
    }

    private fun assumeWorker() {
        val program = runCatching { BundledNatives.executable("woka_pdf") }.getOrNull()
        assumeTrue("woka_pdf is not built for this machine: run natives/pdf/build.sh", program != null)
    }

    private fun settings(): SettingsRepository = GlobalContext.get().get()

    /** The reader on [items], opened at the first, once its label is up. */
    private fun ComposeUiTest.read(items: List<MediaItem>): MediaViewerState {
        val state = MediaViewerState(items[0].file.absolutePath)
        setContent { ViewerUnderTest(state, items, ViewerMedia.Still(poster()), strip = pages) }
        waitUntil(timeoutMillis = OPEN_MS) { onAllNodesWithTag(PAGE_POSITION_TAG).fetchSemanticsNodes().isNotEmpty() }
        return state
    }

    private fun ComposeUiTest.label() = onNodeWithTag(PAGE_POSITION_TAG)

    @Test
    fun `it opens at page 1 and a wheel scroll moves the label and the strip`() = onViewer(0) {
        assumeWorker()
        val state = read(listOf(MediaItem.Document(fixtures.long)))
        label().assertTextEquals("Page 1 of $LONG_PAGES")

        onNodeWithTag(DOCUMENT_STAGE_TAG).performMouseInput { scroll(40f, ScrollWheel.Vertical) }
        waitForIdle()
        assertTrue(state.frameIndex > 0, "the wheel left page 1")
        label().assertTextEquals("Page ${state.frameIndex + 1} of $LONG_PAGES")
        onNodeWithContentDescription("Frame ${state.frameIndex + 1}").assertIsSelected()
    }

    @Test
    fun `a page asked for from outside is scrolled to`() = onViewer(0) {
        assumeWorker()
        val state = read(listOf(MediaItem.Document(fixtures.long)))
        state.frameIndex = 29 // what a click on the strip's 30th entry writes
        waitForIdle()
        label().assertTextEquals("Page 30 of $LONG_PAGES")
        onNodeWithTag("pdf-page-30").assertExists()
    }

    @Test
    fun `PageDown moves a row, two pages at two across`() = onViewer(0) {
        assumeWorker()
        val state = read(listOf(MediaItem.Document(fixtures.long)))
        onNodeWithTag(VIEWER).performKeyInput { pressKey(Key.PageDown) }
        waitForIdle()
        assertEquals(1, state.frameIndex)

        state.pagesAcross = 2
        waitForIdle()
        onNodeWithTag(VIEWER).performKeyInput { pressKey(Key.PageDown) }
        waitForIdle()
        assertEquals(2, state.frameIndex)
        onNodeWithContentDescription("Frame 3").assertIsSelected()
        onNodeWithContentDescription("Frame 4").assertIsSelected()
    }

    @Test
    fun `a stored position opens at its page, and leaving the file stores it`() = onViewer(0) {
        assumeWorker()
        val long = fixtures.long
        settings().setReadingPosition(long.absolutePath, ReadingPosition(page = 20, across = 1, pages = LONG_PAGES))
        val items = listOf(MediaItem.Document(long), MediaItem.Document(fixtures.plain))
        val state = read(items)
        label().assertTextEquals("Page 21 of $LONG_PAGES")

        state.frameIndex = 9
        waitForIdle()
        state.currentId = items[1].file.absolutePath
        waitForIdle()
        assertEquals(9, settings().settings.value.readingPositions[long.absolutePath]?.page)
    }
}
