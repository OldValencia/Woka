package com.woka.feature.viewer.document

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import com.woka.core.pdf.PdfPageSize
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

/**
 * Tells [onWants] which tiles the sheet wants each time it moves on the stage or changes size. The
 * caller keeps them in state, which an equal answer does not touch, so a scroll within a tile
 * recomposes nothing.
 */
internal fun Modifier.tileWants(
    viewport: StageViewport,
    size: PdfPageSize,
    scale: Float,
    onWants: (TileWants) -> Unit
): Modifier = onGloballyPositioned { sheet ->
    val stage = viewport.coordinates?.takeIf { it.isAttached } ?: return@onGloballyPositioned
    val s = tileScale(scale)
    val region = regionInTiles(stage.localBoundingBoxOf(sheet, false), stage.size.toSize(), s / scale)
    val visible = tilesIn(region, size, s)
    val ring = tilesIn(region, size, s, ring = 1) - visible.toSet()
    onWants(TileWants(s, visible, ring))
}

/**
 * A deep zoom's tiles over a sheet (R111-123): the ones [wants] names, drawn as they land, over the
 * whole page's bitmap below. A tile no longer wanted is cancelled and dropped; a new tile scale
 * starts empty.
 */
@Composable
internal fun PageTileLayer(
    file: File,
    page: Int,
    size: PdfPageSize,
    scale: Float,
    wants: TileWants,
    bitmaps: PageBitmaps
) {
    val shown = remember(file, page, wants.s) { mutableStateMapOf<Tile, ImageBitmap>() }
    val jobs = remember(file, page, wants.s) { HashMap<Tile, Job>() }
    val scope = rememberCoroutineScope()
    DisposableEffect(jobs) {
        onDispose { jobs.values.forEach { it.cancel() } }
    }
    LaunchedEffect(jobs, wants) {
        val visible = wants.visible.toSet()
        val wanted = visible + wants.ring
        (jobs.keys - wanted).forEach { jobs.remove(it)?.cancel() }
        (shown.keys - wanted).forEach { shown.remove(it) }
        for (tile in wants.visible + wants.ring) {
            if (tile in shown || tile in jobs) continue
            val cached = bitmaps.cachedTile(file, page, wants.s, tile)
            if (cached != null) {
                shown[tile] = cached
                continue
            }
            val priority = if (tile in visible) PdfPriority.Visible else PdfPriority.Nearby
            jobs[tile] = scope.launch {
                bitmaps.tile(file, page, wants.s, tile, priority)?.let { shown[tile] = it }
                jobs.remove(tile)
            }
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        for ((tile, bitmap) in shown) {
            val at = tileOnScreen(tile, size, wants.s, scale)
            drawImage(bitmap, dstOffset = IntOffset(at.left, at.top), dstSize = IntSize(at.width, at.height))
        }
    }
}
