package com.woka.unit

import androidx.compose.ui.unit.IntSize
import com.woka.core.data.ScalePreset
import com.woka.core.pdf.PdfPageSize
import com.woka.core.pdf.PdfRegion
import com.woka.feature.viewer.document.PageRows
import com.woka.feature.viewer.document.exactRenderScale
import com.woka.feature.viewer.document.exactTileScale
import com.woka.feature.viewer.document.needsTiles
import com.woka.feature.viewer.document.renderBucket
import com.woka.feature.viewer.document.rowInView
import com.woka.feature.viewer.document.scrollContainer
import com.woka.feature.viewer.document.shownFraction
import com.woka.feature.viewer.document.tileScale
import com.woka.feature.viewer.document.tileScaleFor
import com.woka.feature.viewer.document.wholeScaleFor
import com.woka.feature.viewer.shell.SizeMode
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private val A4 = PdfPageSize(595.28f, 841.89f)
private val LANDSCAPE = PdfPageSize(841.89f, 595.28f)
private val STAGE = IntSize(1200, 800)

/**
 * The reader's arithmetic (R111-120): rows of 1–4 pages, one scale for the document, the pill's
 * Fit, Fill and Actual as `pdf-viewer.js`'s `layoutPdf` reckons them, and the render bucket.
 */
class PageLayoutTest {

    /** The row's width in px at [preset], at density 1, as the stage draws it. */
    private fun rowWidth(rows: PageRows, preset: ScalePreset): Float {
        val native = rows.nativeRow(1f)
        val container = scrollContainer(STAGE, native, rows.gapsPx(1f))
        return shownFraction(SizeMode.Preset(preset), container, native) * native.width
    }

    private fun pageHeight(rows: PageRows, preset: ScalePreset): Float {
        val native = rows.nativeRow(1f)
        val container = scrollContainer(STAGE, native, rows.gapsPx(1f))
        return shownFraction(SizeMode.Preset(preset), container, native) * native.height
    }

    private fun near(expected: Float, actual: Float, slack: Float = 2f) =
        assertTrue(abs(expected - actual) <= slack, "expected about $expected, got $actual")

    @Test
    fun `ten pages three across make four rows`() {
        val rows = PageRows(List(10) { A4 }, 3)
        assertEquals(4, rows.rowCount)
        assertEquals(2, rows.rowOf(6))
        assertEquals(9..9, rows.pagesIn(3))
        assertEquals(0, rows.rowOf(-1))
        assertEquals(3, rows.rowOf(99))
    }

    @Test
    fun `one across, Fit is the page's height and Fill the stage's width`() {
        val rows = PageRows(List(5) { A4 }, 1)
        near(800f, pageHeight(rows, ScalePreset.Fit))
        near(1200f, rowWidth(rows, ScalePreset.Fill))
    }

    @Test
    fun `four across, Fit and Fill are the row's width less the gaps`() {
        val rows = PageRows(List(8) { A4 }, 4)
        near(1200f - 3 * 16f, rowWidth(rows, ScalePreset.Fit))
        near(1200f - 3 * 16f, rowWidth(rows, ScalePreset.Fill))
    }

    @Test
    fun `Actual is the printed size, 96 per inch`() {
        val rows = PageRows(listOf(A4), 1)
        near(794f, rowWidth(rows, ScalePreset.Original), slack = 1f)
    }

    @Test
    fun `a landscape page among portrait ones sets the one scale, not a row of its own`() {
        val rows = PageRows(listOf(A4, LANDSCAPE, A4), 1)
        assertEquals(841.89f, rows.widestRowPt)
        assertEquals(841.89f, rows.tallestPagePt)
        assertEquals(595.28f, rows.rowHeightPt(1))
    }

    @Test
    fun `a render rounds up to a quarter octave and stays inside the worker's bound`() {
        near(1f, renderBucket(1f, A4), slack = 1e-4f)
        near(1.1892f, renderBucket(1.1f, A4), slack = 1e-3f)
        near(1.1892f, renderBucket(1.1892f, A4), slack = 1e-3f)
        val deep = renderBucket(40f, A4)
        assertTrue(ceil(max(A4.widthPt, A4.heightPt) * deep) <= PdfRegion.MAX_SIDE)
    }

    /** R111-123: an A4 page's whole bitmap stops at 4096 / 842 = 4.86 px per point. */
    @Test
    fun `a page tiles past what its whole bitmap draws, and tiles stop at the worker's scale`() {
        assertFalse(needsTiles(4.7f, A4, settled = false), "4.7 rounds to 4.76, which the whole page still draws")
        assertTrue(needsTiles(4.9f, A4, settled = false))
        near(5.6569f, tileScale(4.9f), slack = 1e-3f)
        assertEquals(PdfRegion.MAX_SCALE, tileScale(200f))
        assertFalse(needsTiles(1f, A4, settled = false))
    }

    /** R111-124: one to one at rest, the quarter-octave while the zoom moves. */
    @Test
    fun `at rest a tile is drawn at the shown scale, capped at the worker's`() {
        assertEquals(5.3f, tileScaleFor(5.3f, settled = true))
        assertEquals(tileScale(5.3f), tileScaleFor(5.3f, settled = false))
        assertEquals(PdfRegion.MAX_SCALE, exactTileScale(90f))
    }

    /** R111-125: at rest the whole page is drawn at the shown scale, up to the worker's bound. */
    @Test
    fun `at rest a whole page is drawn at the shown scale and tiles past its bound`() {
        assertEquals(1.1f, wholeScaleFor(1.1f, A4, settled = true))
        assertEquals(renderBucket(1.1f, A4), wholeScaleFor(1.1f, A4, settled = false))
        assertEquals(exactRenderScale(40f, A4), wholeScaleFor(40f, A4, settled = true))
        assertTrue(ceil(max(A4.widthPt, A4.heightPt) * exactRenderScale(40f, A4)) <= PdfRegion.MAX_SIDE)
        assertFalse(needsTiles(4.8f, A4, settled = true))
        assertTrue(needsTiles(4.9f, A4, settled = true))
    }

    @Test
    fun `the row in view is the first with more than the slack below the top edge`() {
        val shown = listOf(Triple(4, -500, 6), Triple(5, 22, 600))
        assertEquals(5, rowInView(shown, slackPx = 8))
        assertEquals(4, rowInView(shown, slackPx = 4))
        assertEquals(null, rowInView(emptyList(), 8))
    }
}
