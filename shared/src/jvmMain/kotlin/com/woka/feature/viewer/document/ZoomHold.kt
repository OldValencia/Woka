package com.woka.feature.viewer.document

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.layout
import kotlin.math.roundToInt

/**
 * Keeps [point], in the stage's px, over the same place of the same row while the scale goes from
 * [before] to the view's: the list is asked to be there in the very layout that draws the new
 * scale (1.1.2: it moved a frame later, so for one frame the page jumped, and the jump came back).
 * The row under the point keeps the part of it above the point scaled; the space above the first
 * row and the [gapPx] between rows do not scale, nor does the [insetStartPx] before the pages.
 * Returns the sideways scroll that keeps the point, which [holdSideways] sets once the rows are
 * measured at the new scale.
 */
internal fun holdZoomAnchor(
    view: DocumentView,
    before: Float,
    point: Offset,
    gapPx: Float,
    insetStartPx: Float
): Int {
    val ratio = view.scale / before
    val info = view.list.layoutInfo
    val y = point.y + info.viewportStartOffset
    val shown = info.visibleItemsInfo
    val under = shown.firstOrNull { y < it.offset + it.size } ?: shown.lastOrNull()
    if (under != null) {
        var row = under.index
        // Where the row's top goes, in the list's px: the point stays, what lies above it grows.
        var top = y - (y - under.offset) * ratio
        while (top > 0f && row > 0) {
            row--
            top -= gapPx + view.rows.rowHeightPt(row) * view.scale
        }
        view.list.requestScrollToItem(row, (-top).roundToInt().coerceAtLeast(0))
    }
    val across = view.sideways.value + point.x - insetStartPx
    return (insetStartPx + across * ratio - point.x).roundToInt()
}

/**
 * Pays the sideways scroll a change of scale owes ([ZoomAnchor.left]) in the layout that measures
 * the rows at the new scale: after `horizontalScroll` below learns its new range, before it places
 * the rows, so the frame is drawn there (1.1.2: a frame later, the page jumped across). Goes before
 * `horizontalScroll` in the chain.
 */
internal fun Modifier.holdSideways(view: DocumentView): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    view.anchor.left?.let { left ->
        view.anchor.left = null
        val sideways = view.sideways
        sideways.dispatchRawDelta((left.coerceIn(0, sideways.maxValue) - sideways.value).toFloat())
    }
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}
