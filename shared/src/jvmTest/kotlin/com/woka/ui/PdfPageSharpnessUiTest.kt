package com.woka.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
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
import com.woka.feature.viewer.document.exactRenderScale
import com.woka.feature.viewer.document.pointScale
import com.woka.feature.viewer.document.shownFraction
import com.woka.feature.viewer.shell.MediaViewerState
import com.woka.feature.viewer.shell.SizeMode
import com.woka.feature.viewer.shell.ViewerMedia
import com.woka.feature.viewer.shell.frames.FrameStripModel
import com.woka.support.PdfFixtures
import com.woka.support.ViewerUnderTest
import com.woka.support.onViewer
import com.woka.support.poster
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.junit.Assume.assumeTrue
import org.koin.core.context.GlobalContext
import java.nio.file.Files
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Long enough for the worker to open the document and draw what is on screen. */
private const val DRAW_MS = 10_000L

/** The side of the stage's patch compared with the page's bitmap, px. */
private const val PATCH = 64

private val A4 = PdfPageSize(PDRectangle.A4.width, PDRectangle.A4.height)

/** The channels of [color] as levels, 0–255. */
private fun levels(color: Color) = listOf(color.red, color.green, color.blue).map { (it * 255).roundToInt() }

/**
 * A whole page at rest (R111-125), through the real worker (skipped where it is not built), on a
 * page of text at Fit: the page's bitmap is drawn at the shown scale and copied to the screen
 * pixel for pixel.
 */
@OptIn(ExperimentalTestApi::class)
class PdfPageSharpnessUiTest {

    private val folder = Files.createTempDirectory("woka-pdf-page").toFile()
    private val fixtures = PdfFixtures(folder)

    @AfterTest
    fun deleteFixtures() {
        folder.deleteRecursively()
    }

    @Test
    fun `at rest the page at Fit is the screen's pixels`() = onViewer(0) {
        val program = runCatching { BundledNatives.executable("woka_pdf") }.getOrNull()
        assumeTrue("woka_pdf is not built for this machine: run natives/pdf/build.sh", program != null)
        val file = fixtures.dense
        val state = MediaViewerState(file.absolutePath)
        state.sizeMode = SizeMode.Preset(ScalePreset.Fit)
        val strip = FrameStripModel(frames = listOf(ImageFrame(0, FrameKind.Sequence)))
        setContent { ViewerUnderTest(state, listOf(MediaItem.Document(file)), ViewerMedia.Still(poster()), strip = strip) }
        waitUntil(timeoutMillis = DRAW_MS) { onAllNodesWithTag(PAGE_POSITION_TAG).fetchSemanticsNodes().isNotEmpty() }

        val scale = pointScale(shownFraction(state.sizeMode, state.containerSize, state.nativeSize), density.density)
        val exact = exactRenderScale(scale, A4)
        assertEquals(scale, exact, "Fit is under the whole page's bound")
        val bitmaps: PageBitmaps = GlobalContext.get().get()
        waitUntil(timeoutMillis = DRAW_MS) { bitmaps.cached(file, 0, exact) != null }
        waitForIdle()
        val page = assertNotNull(bitmaps.cached(file, 0, exact))
        val stage = onNodeWithTag(DOCUMENT_STAGE_TAG).fetchSemanticsNode()
        val sheet = onNodeWithTag("${PAGE_SHEET_TAG}1").fetchSemanticsNode()
        val at = sheet.positionInRoot - stage.positionInRoot

        // The patch round the stage's centre, kept inside the sheet.
        val left = (stage.size.width / 2 - PATCH / 2).coerceIn(at.x.toInt(), at.x.toInt() + sheet.size.width - PATCH)
        val top = (stage.size.height / 2 - PATCH / 2).coerceIn(at.y.toInt(), at.y.toInt() + sheet.size.height - PATCH)
        val screen = onNodeWithTag(DOCUMENT_STAGE_TAG).captureToImage().toPixelMap()
        val drawn = page.toPixelMap()
        var ink = 0
        var worst = 0
        for (y in top until top + PATCH) {
            for (x in left until left + PATCH) {
                val expected = levels(drawn[x - at.x.roundToInt(), y - at.y.roundToInt()])
                val actual = levels(screen[x, y])
                if (expected[0] < 128) ink++
                worst = maxOf(worst, expected.zip(actual).maxOf { (e, a) -> abs(e - a) })
            }
        }
        assertTrue(ink > 50, "the patch holds text ($ink dark pixels)")
        assertTrue(worst <= 1, "the screen differs from the page's bitmap by $worst levels")
    }
}
