package com.woka.ui

import androidx.compose.runtime.collectAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.IntSize
import com.woka.core.data.CarouselVisibility
import com.woka.core.data.FrameKind
import com.woka.core.data.ImageFrame
import com.woka.core.data.MediaItem
import com.woka.core.data.ScalePreset
import com.woka.core.data.SettingsRepository
import com.woka.core.system.BundledNatives
import com.woka.feature.viewer.document.PAGE_POSITION_TAG
import com.woka.feature.viewer.document.PAGE_SHEET_TAG
import com.woka.feature.viewer.document.PDF_NIGHT_TAG
import com.woka.feature.viewer.document.pagesAcrossFor
import com.woka.feature.viewer.shell.MediaViewerNormalControls
import com.woka.feature.viewer.shell.MediaViewerState
import com.woka.feature.viewer.shell.SizeMode
import com.woka.feature.viewer.shell.ViewerMedia
import com.woka.feature.viewer.shell.frames.FrameStripModel
import com.woka.support.PICTURE_HEIGHT
import com.woka.support.PICTURE_LEFT
import com.woka.support.PICTURE_TOP
import com.woka.support.PICTURE_WIDTH
import com.woka.support.ViewerUnderTest
import com.woka.support.onViewer
import com.woka.support.poster
import com.woka.support.writePictured
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.junit.Assume.assumeTrue
import org.koin.core.context.GlobalContext
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Long enough for the worker to open the document, draw the page and read its pictures. */
private const val DRAW_MS = 10_000L

/** Night reading (R111-132): the pill's button and the reader's setting, and a page drawn dark round its picture. */
@OptIn(ExperimentalTestApi::class)
class PdfNightUiTest {

    private val folder = Files.createTempDirectory("woka-pdf-night").toFile()

    @AfterTest
    fun deleteFixtures() {
        folder.deleteRecursively()
    }

    private fun settings(): SettingsRepository = GlobalContext.get().get()

    /** [block] with night reading on, off again after it whatever happens: the setting is shared. */
    private fun withNight(on: Boolean, block: () -> Unit) {
        settings().setPdfNightReading(on)
        try {
            block()
        } finally {
            settings().setPdfNightReading(false)
        }
    }

    @Test
    fun `the button turns night reading on and off, and it holds for every PDF`() = onViewer(0) {
        withNight(false) {
            val state = MediaViewerState("a.pdf")
            setContent {
                val night = settings().settings.collectAsState().value.pdfNightReading
                MediaViewerNormalControls(
                    sizeMode = SizeMode.Preset(ScalePreset.Fit),
                    containerSize = IntSize(800, 600),
                    nativeSize = IntSize(794, 1123),
                    onSizeModeChange = {},
                    onOffsetReset = {},
                    carouselMode = CarouselVisibility.AUTO,
                    onToggleCarousel = {},
                    onEdit = {},
                    onInfo = {},
                    isInfoOpen = false,
                    showHdrMode = false,
                    pagesAcross = pagesAcrossFor(state, MediaItem.Document(File("a.pdf")), night, settings()::setPdfNightReading)
                )
            }
            onNodeWithTag(PDF_NIGHT_TAG).performClick()
            waitForIdle()
            assertTrue(settings().settings.value.pdfNightReading)
            val other = pagesAcrossFor(state, MediaItem.Document(File("b.pdf")), settings().settings.value.pdfNightReading)
            assertEquals(true, other?.night, "another PDF opens with night reading on")

            onNodeWithTag(PDF_NIGHT_TAG).performClick()
            waitForIdle()
            assertFalse(settings().settings.value.pdfNightReading)
        }
    }

    /** The sheet's pixel at ([xPt], [yPt]) in the page's points from its top-left corner. */
    private fun ComposeUiTest.pixelAt(xPt: Float, yPt: Float): Color {
        val sheet = onNodeWithTag("${PAGE_SHEET_TAG}1")
        val width = sheet.fetchSemanticsNode().size.width
        val pxPerPt = width / PDRectangle.A4.width
        return sheet.captureToImage().toPixelMap()[(xPt * pxPerPt).toInt(), (yPt * pxPerPt).toInt()]
    }

    @Test
    fun `with night reading on the paper is dark and the picture is as it is`() = onViewer(0) {
        val program = runCatching { BundledNatives.executable("woka_pdf") }.getOrNull()
        assumeTrue("woka_pdf is not built for this machine: run natives/pdf/build.sh", program != null)
        withNight(true) {
            val file = writePictured(folder)
            val state = MediaViewerState(file.absolutePath)
            state.sizeMode = SizeMode.Preset(ScalePreset.Fit)
            val strip = FrameStripModel(frames = listOf(ImageFrame(0, FrameKind.Sequence)))
            setContent { ViewerUnderTest(state, listOf(MediaItem.Document(file)), ViewerMedia.Still(poster()), strip = strip) }
            waitUntil(timeoutMillis = DRAW_MS) { onAllNodesWithTag(PAGE_POSITION_TAG).fetchSemanticsNodes().isNotEmpty() }
            val inPicture = { pixelAt(PICTURE_LEFT + PICTURE_WIDTH / 2, PICTURE_TOP + PICTURE_HEIGHT / 2) }
            waitUntil(timeoutMillis = DRAW_MS) { inPicture().red > 0.8f }

            val paper = pixelAt(PICTURE_LEFT / 2, PDRectangle.A4.height - 40f)
            assertTrue(paper.red < 0.1f && paper.green < 0.1f && paper.blue < 0.1f, "the paper is near black: $paper")
            val picture = inPicture()
            assertTrue(picture.red > 0.8f && picture.green < 0.2f && picture.blue < 0.2f, "the picture is still red: $picture")
        }
    }
}
