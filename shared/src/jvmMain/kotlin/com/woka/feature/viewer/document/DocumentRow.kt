package com.woka.feature.viewer.document

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.woka.core.pdf.PdfPriority
import com.woka.core.ui.theme.Theme
import java.io.File

/** A page's sheet, `"$PAGE_SHEET_TAG$page"` with the page counted from 1, for tests. */
const val PAGE_SHEET_TAG = "pdf-page-"

private val SHEET_SHAPE = RoundedCornerShape(2.dp)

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
    viewport: StageViewport
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(PAGE_GAP_DP.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.Top
    ) {
        for (page in rows.pagesIn(row)) DocumentPage(file, rows, page, scale, settled, priority, bitmaps, viewport)
    }
}

/**
 * One sheet: paper in both themes (`.pdf-page`), blank until its first render, then the last
 * bitmap it had, enlarged or shrunk, until the render at the new scale lands. Past what that
 * bitmap draws, the tiles of the part in view over it (R111-123).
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
    viewport: StageViewport
) {
    val size = rows.pages[page]
    val density = LocalDensity.current.density
    val bucket = renderBucket(scale, size)
    var shown by remember(file, page) { mutableStateOf<ImageBitmap?>(bitmaps.cached(file, page, bucket)) }
    LaunchedEffect(file, page, bucket, priority) {
        bitmaps.render(file, page, bucket, priority)?.let { shown = it }
    }
    val tiled = needsTiles(scale, size)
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
            .background(Theme.viewer.page)
            .then(if (tiled) Modifier.tileWants(viewport, place, size, scale, s) { wants = it } else Modifier)
            .testTag("$PAGE_SHEET_TAG${page + 1}")
    ) {
        shown?.let {
            Image(bitmap = it, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        }
        wants?.takeIf { tiled }?.let { PageTileLayer(file, page, size, scale, it, bitmaps) }
    }
}
