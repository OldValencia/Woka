package com.woka.feature.viewer.document

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.woka.core.pdf.PdfPageSize
import com.woka.core.pdf.PdfPriority
import com.woka.core.ui.theme.Theme
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.roundToInt

/** A zoom resting this long draws the page at its own scale; while it moves, at a quarter-octave. */
private const val SETTLE_MS = 150L

/**
 * Page [page] at [scale], one to one when it is under the whole page's bound, as the viewer's sheets
 * are; past it, zoomed in a presentation (1.1.2), its region on [screen] is tiled as the viewer
 * tiles a deep zoom (R111-123), so a page larger than 4096 px stays sharp. Drawn as [marks] say:
 * darkened with its pictures as they are at night.
 */
@Composable
internal fun PresentedPage(
    file: File,
    page: Int,
    size: PdfPageSize,
    scale: Float,
    bitmaps: PageBitmaps,
    marks: PageMarks,
    screen: StageViewport,
    modifier: Modifier
) {
    var rested by remember(file) { mutableStateOf(scale) }
    LaunchedEffect(scale) {
        delay(SETTLE_MS)
        rested = scale
    }
    val settled = rested == scale
    val bucket = wholeScaleFor(scale, size, settled)
    var shown by remember(file, page) { mutableStateOf(bitmaps.cached(file, page, bucket)?.let { PageBitmap(it, bucket) }) }
    LaunchedEffect(file, page, bucket) {
        bitmaps.render(file, page, bucket, PdfPriority.Visible)?.let { shown = PageBitmap(it, bucket) }
    }
    LaunchedEffect(file, page, marks.night) { if (marks.night) marks.pictures.get(page) }
    val tiled = needsTiles(scale, size, settled)
    val s = tileScaleFor(scale, settled)
    val place = remember(file, page) { SheetPlace() }
    var wants by remember(file, page) { mutableStateOf<TileWants?>(null) }
    LaunchedEffect(tiled, s) {
        if (tiled) place.wants(size, scale, s)?.let { wants = it }
    }
    val density = LocalDensity.current.density
    val paper = if (marks.night) nightColor(Theme.viewer.page) else Theme.viewer.page
    Box(
        modifier
            .size((size.widthPt * scale / density).dp, (size.heightPt * scale / density).dp)
            .background(paper)
            .then(if (tiled) Modifier.tileWants(screen, place, size, scale, s) { wants = it } else Modifier)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val drawn = shown ?: return@Canvas
            val ratio = scale / drawn.scale
            val dst = IntSize((drawn.bitmap.width * ratio).roundToInt(), (drawn.bitmap.height * ratio).roundToInt())
            drawPage(drawn.bitmap, IntOffset.Zero, dst, marks.night, marks.pictures.cached(page), scale)
        }
        wants?.takeIf { tiled }?.let { PageTileLayer(file, page, size, scale, it, bitmaps, marks) }
    }
}
