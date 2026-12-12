package com.woka.feature.viewer.document

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Offset
import com.woka.core.pdf.PdfPriority
import com.woka.feature.viewer.shell.MediaViewerState
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

/** How far ↑/↓ scroll a PDF. */
private const val LINE_DP = 40f

/** What the last composition drew at, so a change of scale can tell how much it changed. */
private class ShownScale(var scale: Float, var rows: PageRows)

/**
 * What ties the stage to the viewer (R111-120): `frameIndex` is the row in view's first page,
 * written as the list scrolls and followed when someone else writes it (the strip, PageUp and
 * PageDown); a new scale or a new number across keeps the page in view; ↑/↓ scroll a line; the
 * rows beside the screen are drawn ahead, with `Nearby`; `pagesShown` is every page on screen.
 */
@Composable
internal fun DocumentScrollEffects(
    file: File,
    view: DocumentView,
    state: MediaViewerState,
    dependencies: DocumentDependencies,
    density: Float,
    /** The space before the first page across, in px: it does not scale. */
    insetStartPx: Float
) {
    val current by rememberUpdatedState(view)
    val slackPx = (ROW_IN_VIEW_SLACK_DP * density).roundToInt()
    val shown = remember(file) { ShownScale(view.scale, view.rows) }

    DisposableEffect(view.rows.across) {
        state.pageStride = view.rows.across
        onDispose { state.pageStride = 1 }
    }
    // A new number across: the page in view first, then the list writes the row in view.
    LaunchedEffect(view.rows) {
        val rows = view.rows
        if (shown.rows !== rows) view.list.scrollToItem(rows.rowOf(state.frameIndex))
        shown.rows = rows
        snapshotFlow { view.list.rowInView(slackPx) }
            .filterNotNull()
            .distinctUntilChanged()
            .collect { row -> state.frameIndex = rows.pagesIn(row).first }
    }
    // Written from outside: go there, unless it is already the row in view.
    LaunchedEffect(state.frameIndex, view.rows) {
        val target = current.rows.rowOf(state.frameIndex)
        val inView = current.list.rowInView(slackPx) ?: return@LaunchedEffect
        if (inView != target) current.list.scrollToItem(target)
    }
    // A new scale holds the point asked for in the layout that draws it (holdSideways, across).
    SideEffect {
        val before = shown.scale
        if (before == view.scale) return@SideEffect
        shown.scale = view.scale
        if (before <= 0f || shown.rows !== view.rows) return@SideEffect
        val point = view.anchor.point ?: Offset(view.container.width / 2f, 0f)
        view.anchor.point = null
        view.anchor.left = holdZoomAnchor(view, before, point, PAGE_GAP_DP * density, insetStartPx)
    }
    val lines = remember(file) { state.lineEvent.seq }
    LaunchedEffect(state.lineEvent.seq) {
        if (state.lineEvent.seq == lines) return@LaunchedEffect
        current.list.animateScrollBy(state.lineDirection * LINE_DP * density)
    }
    LaunchedEffect(view.visibleRows, view.rows) {
        val shownRows = view.visibleRows
        val pages = if (shownRows.isEmpty()) IntRange.EMPTY else view.rows.pagesIn(shownRows.first).first..view.rows.pagesIn(shownRows.last).last
        state.pagesShown = pages
    }
    LaunchedEffect(view.visibleRows, view.scale, view.settled, view.rows) {
        val rows = view.rows
        val shownRows = view.visibleRows
        if (shownRows.isEmpty()) return@LaunchedEffect
        for (row in listOf(shownRows.first - 1, shownRows.last + 1)) {
            if (row !in 0 until rows.rowCount) continue
            for (page in rows.pagesIn(row)) {
                val bucket = wholeScaleFor(view.scale, rows.pages[page], view.settled)
                launch { dependencies.bitmaps.render(file, page, bucket, PdfPriority.Nearby) }
            }
        }
    }
    ReadingPositionEffect(file, view, dependencies.settings)
}
