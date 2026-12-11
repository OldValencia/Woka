package com.woka.feature.viewer.document

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import com.woka.core.pdf.PdfPageSize
import com.woka.core.pdf.PdfPicture
import com.woka.core.pdf.PdfPriority
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File

/** The stage's layout, set as it is placed, which each sheet reads its own bounds against. */
internal class StageViewport {
    var coordinates: LayoutCoordinates? = null
}

/** The tiles a sheet wants at tile scale [s]: [visible] on screen, [ring] the ones around them. */
@Immutable
internal data class TileWants(val s: Float, val visible: List<Tile>, val ring: List<Tile>)

/** Where a sheet last was on the stage, in px: kept for the tile scale changing while it stands still. */
internal class SheetPlace {
    var sheet: Rect? = null
    var stage: Size = Size.Zero

    /** The tiles the sheet wants at tile scale [s], or null before it was first placed. */
    fun wants(size: PdfPageSize, scale: Float, s: Float): TileWants? {
        val bounds = sheet ?: return null
        val region = regionInTiles(bounds, stage, s / scale)
        val visible = tilesIn(region, size, s)
        return TileWants(s, visible, tilesIn(region, size, s, ring = 1) - visible.toSet())
    }
}

/**
 * Keeps [place] where the sheet is on the stage and tells [onWants] the tiles it wants at [s] each
 * time it moves or changes size. The caller keeps them in state, which an equal answer does not
 * touch, so a scroll within a tile recomposes nothing.
 */
internal fun Modifier.tileWants(
    viewport: StageViewport,
    place: SheetPlace,
    size: PdfPageSize,
    scale: Float,
    s: Float,
    onWants: (TileWants) -> Unit
): Modifier = onGloballyPositioned { sheet ->
    val stage = viewport.coordinates?.takeIf { it.isAttached } ?: return@onGloballyPositioned
    place.sheet = stage.localBoundingBoxOf(sheet, false)
    place.stage = stage.size.toSize()
    place.wants(size, scale, s)?.let(onWants)
}

/**
 * A deep zoom's tiles over a sheet (R111-123): the ones [wants] names, drawn as they land, over the
 * whole page's bitmap below. A tile no longer wanted is cancelled and dropped. At a new tile scale
 * the last scale's tiles stay under the new ones until these cover the view (R111-124). They are
 * drawn as the page below them is, darkened while night reading is on (R111-132).
 */
@Composable
internal fun PageTileLayer(
    file: File,
    page: Int,
    size: PdfPageSize,
    scale: Float,
    wants: TileWants,
    bitmaps: PageBitmaps,
    marks: PageMarks
) {
    val sets = remember(file, page) { TileSets(wants.s) }
    val jobs = remember(file, page) { HashMap<Tile, Job>() }
    val latest by rememberUpdatedState(wants)
    val scope = rememberCoroutineScope()
    DisposableEffect(jobs) {
        onDispose { jobs.values.forEach { it.cancel() } }
    }
    LaunchedEffect(sets, wants) {
        if (sets.aim(wants.s)) {
            jobs.values.forEach { it.cancel() }
            jobs.clear()
        }
        val front = sets.front
        val visible = wants.visible.toSet()
        val wanted = visible + wants.ring
        (jobs.keys - wanted).forEach { jobs.remove(it)?.cancel() }
        (front.shown.keys - wanted).forEach { front.shown.remove(it) }
        for (tile in wants.visible + wants.ring) {
            if (tile in front.shown || tile in jobs) continue
            val cached = bitmaps.cachedTile(file, page, front.s, tile)
            if (cached != null) {
                front.shown[tile] = cached
                continue
            }
            val priority = if (tile in visible) PdfPriority.Visible else PdfPriority.Nearby
            jobs[tile] = scope.launch {
                bitmaps.tile(file, page, front.s, tile, priority)?.let { front.shown[tile] = it }
                jobs.remove(tile)
                sets.covered(latest.visible)
            }
        }
        sets.covered(wants.visible)
    }
    Canvas(Modifier.fillMaxSize()) {
        val pictures = marks.pictures.cached(page)
        sets.back?.let { drawTiles(it, size, scale, marks.night, pictures) }
        drawTiles(sets.front, size, scale, marks.night, pictures)
    }
}

/** [set]'s tiles, each where its own tile scale puts it at [scale], as [drawPage] draws a page. */
private fun DrawScope.drawTiles(set: TileSet, size: PdfPageSize, scale: Float, night: Boolean, pictures: List<PdfPicture>?) {
    for ((tile, bitmap) in set.shown) {
        val at = tileOnScreen(tile, size, set.s, scale)
        drawPage(bitmap, IntOffset(at.left, at.top), IntSize(at.width, at.height), night, pictures, scale)
    }
}
