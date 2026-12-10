package com.woka.feature.viewer.document

import androidx.compose.ui.unit.IntSize
import com.woka.core.data.ScalePreset
import com.woka.core.pdf.PdfPageSize
import com.woka.core.pdf.PdfRegion
import com.woka.feature.viewer.shell.SizeMode
import kotlin.math.ceil
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** Between two pages of a row and between two rows (`PAGE_GAP` in `pdf-viewer.js`). */
const val PAGE_GAP_DP = 16f

/** A point at its printed size: 96 per inch over 72 (the mockup's `ACTUAL_WIDTH`). */
const val DP_PER_POINT = 4f / 3f

/** The most pages a row holds (`#pdf-across`). */
const val MAX_ACROSS = 4

/** How much of a row must be left below the top edge for it to be the row in view (`onPdfScroll`). */
const val ROW_IN_VIEW_SLACK_DP = 8f

/**
 * A document's pages laid out [across] to a row (R111-120). One scale serves the whole document,
 * reckoned on its widest row and its tallest page, so a landscape page among portrait ones does not
 * make the zoom jump as it scrolls past.
 */
class PageRows(val pages: List<PdfPageSize>, across: Int) {
    val across: Int = across.coerceIn(1, MAX_ACROSS)
    val rowCount: Int = (pages.size + this.across - 1) / this.across

    fun rowOf(page: Int): Int = page.coerceIn(0, max(0, pages.lastIndex)) / across

    fun pagesIn(row: Int): IntRange = row * across until min((row + 1) * across, pages.size)

    /** The widest row's pages side by side, in points, without the gaps, which do not scale. */
    val widestRowPt: Float = (0 until rowCount).maxOfOrNull { row ->
        pagesIn(row).sumOf { pages[it].widthPt.toDouble() }.toFloat()
    } ?: 0f

    val tallestPagePt: Float = pages.maxOfOrNull { it.heightPt } ?: 0f

    fun rowHeightPt(row: Int): Float = pagesIn(row).maxOfOrNull { pages[it].heightPt } ?: 0f

    /** The gaps inside the widest row, in px. */
    fun gapsPx(density: Float): Int = ((across - 1) * PAGE_GAP_DP * density).roundToInt()

    /** The widest row by the tallest page at Actual, in px: what the pill sizes. */
    fun nativeRow(density: Float): IntSize = IntSize(
        (widestRowPt * DP_PER_POINT * density).roundToInt(),
        (tallestPagePt * DP_PER_POINT * density).roundToInt()
    )
}

/**
 * The container the pill reckons in: the stage less the row's gaps, and never taller than the row
 * at full width. A scroll has no bottom to fill to, so `fillPercent` is then the row's width and
 * `fitPercent` the smaller of a row's width and one page's height, the mockup's `layoutPdf`.
 */
fun scrollContainer(stage: IntSize, native: IntSize, gapsPx: Int): IntSize {
    if (stage == IntSize.Zero || native.width <= 0 || native.height <= 0) return stage
    val width = (stage.width - gapsPx).coerceAtLeast(1)
    val height = min(stage.height.toLong(), width.toLong() * native.height / native.width).toInt()
    return IntSize(width, height.coerceAtLeast(1))
}

/** The size shown, as a fraction of Actual, un-rounded as `computeGraphicsScale` keeps it. */
fun shownFraction(mode: SizeMode, container: IntSize, native: IntSize): Float {
    if (container == IntSize.Zero || native.width <= 0 || native.height <= 0) return 1f
    val across = container.width.toFloat() / native.width
    val down = container.height.toFloat() / native.height
    return when (mode) {
        is SizeMode.Zoom -> mode.percent / 100f
        is SizeMode.Preset -> when (mode.preset) {
            ScalePreset.Fit -> min(across, down)
            ScalePreset.Fill -> max(across, down)
            ScalePreset.Original -> 1f
        }
    }
}

/** Pixels per point at [fraction] of Actual. */
fun pointScale(fraction: Float, density: Float): Float = fraction * DP_PER_POINT * density

/** [scale] rounded up to the next quarter-octave, so a wheel zoom renders anew at most every ~19%. */
fun scaleBucket(scale: Float): Float {
    val steps = ceil(log2(scale.coerceAtLeast(1e-3f)) * 4f - 1e-4f)
    return 2f.pow(steps / 4f)
}

/**
 * The scale a page is drawn whole at for [scale]: its [scaleBucket], no larger than the worker's
 * 4096 px a side (half a pixel short, as `PdfStillDecoder` keeps it, because `PdfRegion.whole`
 * rounds up).
 */
fun renderBucket(scale: Float, page: PdfPageSize): Float = min(scaleBucket(scale), wholeCap(page))

/** A whole page's scale once the zoom rests (R111-125): the shown scale itself, up to the clamp. */
fun exactRenderScale(scale: Float, page: PdfPageSize): Float = min(scale, wholeCap(page))

/** The scale a page is drawn whole at: one to one at rest, the quarter-octave while the scale moves. */
fun wholeScaleFor(scale: Float, page: PdfPageSize, settled: Boolean): Float =
    if (settled) exactRenderScale(scale, page) else renderBucket(scale, page)

/** The largest scale [page] is drawn whole at: 4096 px on its longer side, half a pixel short. */
private fun wholeCap(page: PdfPageSize): Float =
    (PdfRegion.MAX_SIDE - 0.5f) / max(page.widthPt, page.heightPt).coerceAtLeast(1f)

/** The scale a deep zoom's tiles are drawn at (R111-123): the bucket, unclamped but for the worker's. */
fun tileScale(scale: Float): Float = min(scaleBucket(scale), PdfRegion.MAX_SCALE)

/** A tile's scale once the zoom rests (R111-124): the shown scale itself, so a tile is drawn one to one. */
fun exactTileScale(scale: Float): Float = min(scale, PdfRegion.MAX_SCALE)

/** The scale tiles are drawn at: one to one at rest, the quarter-octave while the scale moves. */
fun tileScaleFor(scale: Float, settled: Boolean): Float = if (settled) exactTileScale(scale) else tileScale(scale)

/** Whether [page] at [scale] is past what its whole bitmap draws, and its region in view is tiled. */
fun needsTiles(scale: Float, page: PdfPageSize, settled: Boolean): Boolean =
    tileScaleFor(scale, settled) > wholeScaleFor(scale, page, settled)

/**
 * The row in view from the list's visible rows ([index] to its top and bottom in px, relative to
 * the content's top edge): the first with more than [slackPx] below the edge.
 */
fun rowInView(visible: List<Triple<Int, Int, Int>>, slackPx: Int): Int? =
    visible.firstOrNull { (_, _, bottom) -> bottom > slackPx }?.first
