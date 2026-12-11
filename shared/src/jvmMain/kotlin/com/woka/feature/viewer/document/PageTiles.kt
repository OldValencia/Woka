package com.woka.feature.viewer.document

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntRect
import com.woka.core.pdf.PdfPageSize
import com.woka.core.pdf.PdfRegion
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt

/** A deep zoom's tile side, px at the tile scale (R111-123; R111-003: 2 ms a tile at 4× and 8×). */
const val TILE_PX = 512

/** One tile of a page, counted from its top-left. */
data class Tile(val column: Int, val row: Int)

/** The page's width and height in px at tile scale [s], rounded up as `PdfRegion.whole` rounds them. */
private fun pagePx(page: PdfPageSize, s: Float): Pair<Int, Int> =
    ceil(page.widthPt * s).toInt() to ceil(page.heightPt * s).toInt()

/**
 * The part of a sheet the stage shows, in px at tile scale: [sheet] is the sheet's bounds in the
 * stage, [stage] the stage's size, [ratio] the tile scale over the shown scale. Empty when the
 * sheet is off the stage.
 */
fun regionInTiles(sheet: Rect, stage: Size, ratio: Float): Rect {
    val shown = sheet.intersect(Rect(Offset.Zero, stage))
    if (shown.width <= 0f || shown.height <= 0f) return Rect.Zero
    val local = shown.translate(-sheet.left, -sheet.top)
    return Rect(local.left * ratio, local.top * ratio, local.right * ratio, local.bottom * ratio)
}

/**
 * The tiles [region] (px at tile scale [s], from the page's top-left) touches, widened by [ring]
 * tiles each way and clipped to the page, the nearest to the region's centre first.
 */
fun tilesIn(region: Rect, page: PdfPageSize, s: Float, ring: Int = 0): List<Tile> {
    if (region.width <= 0f || region.height <= 0f) return emptyList()
    val (width, height) = pagePx(page, s)
    val columns = span(region.left, region.right, ring, (width - 1) / TILE_PX)
    val rows = span(region.top, region.bottom, ring, (height - 1) / TILE_PX)
    val centre = region.center
    return columns.flatMap { column -> rows.map { row -> Tile(column, row) } }.sortedBy { tile ->
        val dx = (tile.column + 0.5f) * TILE_PX - centre.x
        val dy = (tile.row + 0.5f) * TILE_PX - centre.y
        dx * dx + dy * dy
    }
}

/** The tile indices from [start] to [end] px, widened by [ring] and kept within 0..[last]. */
private fun span(start: Float, end: Float, ring: Int, last: Int): IntRange {
    val first = (floor(start / TILE_PX).toInt() - ring).coerceAtLeast(0)
    val final = (ceil(end / TILE_PX).toInt() - 1 + ring).coerceAtMost(last)
    return first..final
}

/** What the worker draws for [tile] of page [page], [size] points, at tile scale [s]. */
fun tileRegion(page: Int, size: PdfPageSize, s: Float, tile: Tile): PdfRegion {
    val (width, height) = pagePx(size, s)
    val left = tile.column * TILE_PX
    val top = tile.row * TILE_PX
    return PdfRegion(
        page = page,
        scale = s,
        left = left.toFloat(),
        top = top.toFloat(),
        width = min(TILE_PX, width - left),
        height = min(TILE_PX, height - top)
    )
}

/**
 * Where [tile] lands on the sheet, in px at the shown [scale]: its edges in tile px times
 * `scale / s`, rounded, so two neighbours round their shared edge alike and meet with no gap.
 */
fun tileOnScreen(tile: Tile, size: PdfPageSize, s: Float, scale: Float): IntRect {
    val (width, height) = pagePx(size, s)
    val ratio = scale / s
    fun edge(px: Int): Int = (px * ratio).roundToInt()
    return IntRect(
        left = edge(tile.column * TILE_PX),
        top = edge(tile.row * TILE_PX),
        right = edge(min((tile.column + 1) * TILE_PX, width)),
        bottom = edge(min((tile.row + 1) * TILE_PX, height))
    )
}
