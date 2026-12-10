package com.woka.feature.viewer.document

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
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
 * rows beside the screen are drawn ahead, with `Nearby`.
 */
@Composable
internal fun DocumentScrollEffects(
    file: File,
    view: DocumentView,
    state: MediaViewerState,
    dependencies: DocumentDependencies,
    density: Float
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
    LaunchedEffect(view.scale) {
        val before = shown.scale
        shown.scale = view.scale
        if (before == view.scale || before <= 0f || shown.rows !== view.rows) return@LaunchedEffect
        val ratio = view.scale / before
        val point = view.anchor.point ?: Offset(view.container.width / 2f, 0f)
        view.anchor.point = null
        val index = view.list.firstVisibleItemIndex
        val offset = view.list.firstVisibleItemScrollOffset
        val across = view.sideways.value
        withFrameNanos { }
        val top = (offset + point.y) * ratio - point.y
        if (top >= 0f) {
            view.list.scrollToItem(index, top.roundToInt())
        } else {
            view.list.scrollToItem(index)
            view.list.scrollBy(top)
        }
        val left = ((across + point.x) * ratio - point.x).roundToInt()
        view.sideways.scrollTo(left.coerceIn(0, view.sideways.maxValue))
    }
    val lines = remember(file) { state.lineEvent.seq }
    LaunchedEffect(state.lineEvent.seq) {
        if (state.lineEvent.seq == lines) return@LaunchedEffect
        current.list.animateScrollBy(state.lineDirection * LINE_DP * density)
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
