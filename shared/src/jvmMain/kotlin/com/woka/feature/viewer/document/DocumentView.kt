package com.woka.feature.viewer.document

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntSize
import com.woka.core.pdf.PdfPriority
import com.woka.feature.viewer.shell.MediaViewerState
import com.woka.feature.viewer.shell.SizeMode
import com.woka.feature.viewer.shell.percentIn
import com.woka.feature.viewer.shell.sizeModeFor
import com.woka.feature.viewer.shell.stepDown
import com.woka.feature.viewer.shell.stepUp
import com.woka.feature.viewer.shell.zoomBounds
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Where a Ctrl + wheel asked the zoom to hold still, in the stage's px; read once by the effect
 * that keeps the view in place when the scale changes. Null keeps the top edge and the middle.
 * [left] is the sideways scroll that change still owes, paid by [holdSideways] in its layout.
 */
internal class ZoomAnchor {
    var point: Offset? = null
    var left: Int? = null
}

/** One composition's view of the stage, for its effects and its gestures. */
internal class DocumentView(
    val list: LazyListState,
    val sideways: ScrollState,
    val rows: PageRows,
    /** Px per point. */
    val scale: Float,
    /** Whether [scale] has held still long enough for pages to be drawn at it one to one (R111-124). */
    val settled: Boolean,
    val container: IntSize,
    val native: IntSize,
    val visibleRows: IntRange,
    val anchor: ZoomAnchor
) {
    /** The rows on screen are urgent; the one the list composes ahead of them is not. */
    fun priorityOf(row: Int): PdfPriority = if (row in visibleRows) PdfPriority.Visible else PdfPriority.Nearby
}

/** The rows the list has on screen. */
internal fun LazyListState.visibleRows(): IntRange {
    val shown = layoutInfo.visibleItemsInfo
    return if (shown.isEmpty()) IntRange.EMPTY else shown.first().index..shown.last().index
}

/** The row in view (`onPdfScroll`): the first with more than [slackPx] below the top edge. */
internal fun LazyListState.rowInView(slackPx: Int): Int? {
    val top = layoutInfo.viewportStartOffset + layoutInfo.beforeContentPadding
    val shown = layoutInfo.visibleItemsInfo.map { Triple(it.index, it.offset - top, it.offset + it.size - top) }
    return rowInView(shown, slackPx)
}

/**
 * Ctrl + wheel zooms one geometric step a notch, as `mediaViewerGestures` does on a picture, and
 * marks the cursor as the point to hold. Read at the initial pass, so the list never scrolls on it.
 */
internal fun Modifier.documentZoom(
    view: DocumentView,
    state: MediaViewerState,
    onSizeModeChange: (SizeMode) -> Unit
): Modifier = pointerInput(view.anchor) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val ctrl = event.keyboardModifiers.isCtrlPressed || event.keyboardModifiers.isMetaPressed
            if (event.type != PointerEventType.Scroll || !ctrl) continue
            val change = event.changes.first()
            val delta = change.scrollDelta.y
            val container = state.containerSize
            val native = state.nativeSize
            val bounds = zoomBounds(container, native)
            var percent = state.sizeMode.percentIn(container, native)
            repeat(abs(delta).roundToInt().coerceIn(1, 3)) {
                percent = if (delta > 0) stepDown(percent, bounds) else stepUp(percent, bounds)
            }
            view.anchor.point = change.position
            onSizeModeChange(sizeModeFor(percent, container, native))
            state.zoomHudEvent.raise()
            event.changes.forEach { it.consume() }
        }
    }
}
