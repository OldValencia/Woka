package com.woka.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.ScrollWheel
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.unit.toSize
import com.woka.core.data.FrameKind
import com.woka.core.data.ImageFrame
import com.woka.core.data.MediaItem
import com.woka.core.data.ScalePreset
import com.woka.core.pdf.PdfPageSize
import com.woka.core.system.BundledNatives
import com.woka.feature.viewer.document.DOCUMENT_STAGE_TAG
import com.woka.feature.viewer.document.PAGE_POSITION_TAG
import com.woka.feature.viewer.document.PAGE_SHEET_TAG
import com.woka.feature.viewer.document.PageBitmaps
import com.woka.feature.viewer.document.Tile
import com.woka.feature.viewer.document.exactTileScale
import com.woka.feature.viewer.document.needsTiles
import com.woka.feature.viewer.document.pointScale
import com.woka.feature.viewer.document.regionInTiles
import com.woka.feature.viewer.document.shownFraction
import com.woka.feature.viewer.document.tilesIn
import com.woka.feature.viewer.shell.MediaViewerState
import com.woka.feature.viewer.shell.SizeMode
import com.woka.feature.viewer.shell.ViewerMedia
import com.woka.feature.viewer.shell.frames.FrameStripModel
import com.woka.support.LONG_PAGES
import com.woka.support.PdfFixtures
import com.woka.support.ViewerUnderTest
import com.woka.support.onViewer
import com.woka.support.poster
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.junit.Assume.assumeTrue
import org.koin.core.context.GlobalContext
import java.io.File
import java.nio.file.Files
import kotlin.math.ceil
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Long enough for the worker to open the document and draw what is on screen. */
private const val DRAW_MS = 10_000L

/** `PdfFixtures.long`'s pages. */
private val A4 = PdfPageSize(PDRectangle.A4.width, PDRectangle.A4.height)

private val pages = FrameStripModel(frames = (0 until LONG_PAGES).map { ImageFrame(it, FrameKind.Sequence) })

/**
 * Deep zoom (R111-123), through the real worker (skipped where it is not built), on forty A4 pages:
 * past what a page's whole bitmap draws, the tiles of the part in view are drawn, and only those; at
 * rest, at the shown scale itself (R111-124).
 */
@OptIn(ExperimentalTestApi::class)
class PdfDeepZoomUiTest {

    private val folder = Files.createTempDirectory("woka-pdf-zoom").toFile()
    private val fixtures = PdfFixtures(folder)

    @AfterTest
    fun deleteFixtures() {
        folder.deleteRecursively()
    }

    private fun bitmaps(): PageBitmaps = GlobalContext.get().get()

    /** The reader on [file] at Fit, once its label is up. */
    private fun ComposeUiTest.read(file: File): MediaViewerState {
        val program = runCatching { BundledNatives.executable("woka_pdf") }.getOrNull()
        assumeTrue("woka_pdf is not built for this machine: run natives/pdf/build.sh", program != null)
        val state = MediaViewerState(file.absolutePath)
        state.sizeMode = SizeMode.Preset(ScalePreset.Fit)
        setContent { ViewerUnderTest(state, listOf(MediaItem.Document(file)), ViewerMedia.Still(poster()), strip = pages) }
        waitUntil(timeoutMillis = DRAW_MS) { onAllNodesWithTag(PAGE_POSITION_TAG).fetchSemanticsNodes().isNotEmpty() }
        return state
    }

    /** Px per point, as the stage reckons it. */
    private fun ComposeUiTest.scale(state: MediaViewerState): Float =
        pointScale(shownFraction(state.sizeMode, state.containerSize, state.nativeSize), density.density)

    /** The tiles of page [page] (from 0) the stage shows now, from the sheet's and the stage's bounds. */
    private fun ComposeUiTest.tilesShown(state: MediaViewerState, page: Int): List<Tile> {
        val stage = onNodeWithTag(DOCUMENT_STAGE_TAG).fetchSemanticsNode()
        val sheet = onNodeWithTag("$PAGE_SHEET_TAG${page + 1}").fetchSemanticsNode()
        val at = sheet.positionInRoot - stage.positionInRoot
        val bounds = Rect(at, sheet.size.toSize())
        val scale = scale(state)
        val s = exactTileScale(scale)
        return tilesIn(regionInTiles(bounds, stage.size.toSize(), s / scale), A4, s)
    }

    private fun ComposeUiTest.awaitTiles(file: File, state: MediaViewerState, page: Int) {
        val s = exactTileScale(scale(state))
        waitUntil(timeoutMillis = DRAW_MS) {
            tilesShown(state, page).all { bitmaps().cachedTile(file, page, s, it) != null }
        }
    }

    @Test
    fun `at Fit no tile is asked`() = onViewer(0) {
        val file = fixtures.long
        val state = read(file)
        waitForIdle()
        val scale = scale(state)
        assertFalse(needsTiles(scale, A4, settled = true))
        assertNull(bitmaps().cachedTile(file, 0, exactTileScale(scale), Tile(0, 0)))
    }

    @Test
    fun `at 800 percent the tiles in view are drawn and the far corner is not`() = onViewer(0) {
        val file = fixtures.long
        val state = read(file)
        state.sizeMode = SizeMode.Zoom(800)
        waitForIdle()
        assertTrue(needsTiles(scale(state), A4, settled = true))
        val shown = tilesShown(state, 0)
        assertTrue(shown.isNotEmpty(), "page 1 is on the stage")
        awaitTiles(file, state, 0)
        val s = exactTileScale(scale(state))
        val corner = Tile(ceil(A4.widthPt * s / 512).toInt() - 1, ceil(A4.heightPt * s / 512).toInt() - 1)
        assertFalse(corner in shown, "the far corner is off the stage")
        assertNull(bitmaps().cachedTile(file, 0, s, corner))
    }

    @Test
    fun `a scroll draws the tiles now in view`() = onViewer(0) {
        val file = fixtures.long
        val state = read(file)
        state.sizeMode = SizeMode.Zoom(800)
        waitForIdle()
        awaitTiles(file, state, 0)
        val before = tilesShown(state, 0).toSet()
        onNodeWithTag(DOCUMENT_STAGE_TAG).performMouseInput { scroll(30f, ScrollWheel.Vertical) }
        waitForIdle()
        val after = tilesShown(state, 0)
        assertTrue(after.any { it !in before }, "the scroll brought new tiles of page 1 into view")
        awaitTiles(file, state, 0)
    }
}
