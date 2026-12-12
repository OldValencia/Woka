package com.woka.feature.viewer.document

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.woka.core.pdf.PdfPriority
import com.woka.core.ui.theme.Theme
import java.io.File
import kotlin.math.roundToInt

/** A page's sheet, `"$PAGE_SHEET_TAG$page"` with the page counted from 1, for tests. */
const val PAGE_SHEET_TAG = "pdf-page-"

private val SHEET_SHAPE = RoundedCornerShape(2.dp)

/** A page's whole bitmap and the scale it was drawn at, px per point. */
@Immutable
internal class PageBitmap(val bitmap: ImageBitmap, val scale: Float)

/** One row's pages, centred, 16 dp apart (`.pdf-pages`). */
@Composable
internal fun DocumentRow(
    file: File,
    rows: PageRows,
    row: Int,
    scale: Float,
    settled: Boolean,
    priority: PdfPriority,
    bitmaps: PageBitmaps,
    viewport: StageViewport,
    marks: PageMarks
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(PAGE_GAP_DP.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.Top
    ) {
        for (page in rows.pagesIn(row)) DocumentPage(file, rows, page, scale, settled, priority, bitmaps, viewport, marks)
    }
}

/**
 * One sheet: paper in both themes (`.pdf-page`), blank until its first render, then the last
 * bitmap it had, enlarged or shrunk, until the render at the new scale lands; at rest that render
 * is at the shown scale itself (R111-125). Past what that bitmap draws, the tiles of the part in
 * view over it (R111-123), and over all of it the selection (R111-129) and find's matches while the
 * bar is open (R111-103). Night reading darkens the paper and the pixels, but not the pictures (R111-132).
 */
@Composable
private fun DocumentPage(
    file: File,
    rows: PageRows,
    page: Int,
    scale: Float,
    settled: Boolean,
    priority: PdfPriority,
    bitmaps: PageBitmaps,
    viewport: StageViewport,
    marks: PageMarks
) {
    val size = rows.pages[page]
    val density = LocalDensity.current.density
    val bucket = wholeScaleFor(scale, size, settled)
    var shown by remember(file, page) { mutableStateOf(bitmaps.cached(file, page, bucket)?.let { PageBitmap(it, bucket) }) }
    // Its text, for selection, once it is shown (R111-129); find reads the same.
    LaunchedEffect(file, page) { marks.texts.get(page) }
    // Its links, to follow (R111-130).
    LaunchedEffect(file, page) { marks.links.get(page) }
    // Its pictures, which night reading draws as they are (R111-132).
    LaunchedEffect(file, page, marks.night) { if (marks.night) marks.pictures.get(page) }
    LaunchedEffect(file, page, bucket, priority) {
        bitmaps.render(file, page, bucket, priority)?.let { shown = PageBitmap(it, bucket) }
    }
    val tiled = needsTiles(scale, size, settled)
    val s = tileScaleFor(scale, settled)
    val place = remember(file, page) { SheetPlace() }
    var wants by remember(file, page) { mutableStateOf<TileWants?>(null) }
    // The zoom came to rest with the sheet standing still: no move reports the new tile scale.
    LaunchedEffect(tiled, s) {
        if (tiled) place.wants(size, scale, s)?.let { wants = it }
    }
    Box(
        modifier = Modifier
            .size((size.widthPt * scale / density).dp, (size.heightPt * scale / density).dp)
            .shadow(4.dp, SHEET_SHAPE, ambientColor = Theme.viewer.pageShadow, spotColor = Theme.viewer.pageShadow)
            .clip(SHEET_SHAPE)
            .background(if (marks.night) nightColor(Theme.viewer.page) else Theme.viewer.page)
            .then(if (tiled) Modifier.tileWants(viewport, place, size, scale, s) { wants = it } else Modifier)
            .selectText(page, scale, marks)
            .testTag("$PAGE_SHEET_TAG${page + 1}")
    ) {
        shown?.let { drawn ->
            // Its own size times the scale over its scale: at rest that is its own size, copied pixel
            // for pixel (R111-125), where stretching it over the sheet would resample by a pixel.
            Canvas(Modifier.fillMaxSize()) {
                val ratio = scale / drawn.scale
                val width = (drawn.bitmap.width * ratio).roundToInt()
                val dst = IntSize(width, (drawn.bitmap.height * ratio).roundToInt())
                drawPage(drawn.bitmap, IntOffset.Zero, dst, marks.night, marks.pictures.cached(page), scale)
            }
        }
        wants?.takeIf { tiled }?.let { PageTileLayer(file, page, size, scale, it, bitmaps, marks) }
        SelectionLayer(marks.selection, page, marks.texts, scale)
        FindHits(marks.find.takeIf { marks.finding }, page, scale)
        SelectionMenuOn(page, marks)
        PageMenuOn(page, marks)
        LinkHint(page, marks.links)
    }
}
