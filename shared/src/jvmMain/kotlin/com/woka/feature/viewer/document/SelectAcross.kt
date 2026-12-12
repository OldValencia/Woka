package com.woka.feature.viewer.document

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min

/** Within this of the stage's top or bottom, a selection drag scrolls the pages. */
private val EDGE = 32.dp

/** The most a selection drag scrolls in one tick, at or past the stage's edge. */
private val MOST_PER_TICK = 24.dp

/** How often a selection drag held at the edge scrolls again, without the pointer moving. */
private const val TICK_MS = 16L

/** How much more a page's distance down counts than across, picking the page under the pointer. */
private const val ROW_WEIGHT = 4f

/** Where each page's sheet is, while it is on the stage: a drag maps the pointer to a page by it. */
class SheetPlaces {
    private val places = HashMap<Int, LayoutCoordinates>()

    internal fun put(page: Int, sheet: LayoutCoordinates) {
        places[page] = sheet
    }

    internal fun forget(page: Int, sheet: LayoutCoordinates?) {
        if (places[page] === sheet) places.remove(page)
    }

    /** The page under [at], a point in [stage], or the nearest, a row away counting more; and the point in its sheet. */
    internal fun under(stage: LayoutCoordinates, at: Offset): Pair<Int, Offset>? {
        if (!stage.isAttached) return null
        val near = places.entries.filter { it.value.isAttached }.map { (page, sheet) ->
            val local = sheet.localPositionOf(stage, at)
            val across = max(max(-local.x, local.x - sheet.size.width), 0f)
            val down = max(max(-local.y, local.y - sheet.size.height), 0f)
            Triple(page, local, across + ROW_WEIGHT * down)
        }
        return near.minByOrNull { it.third }?.let { it.first to it.second }
    }
}

/**
 * A selection drag over the pages (1.1.2, `#viewer/pdf-select-pages`): once a press on text
 * ([DocumentSelection.pressed]) drags, the end follows the pointer onto whichever page it is over,
 * and held near the stage's top or bottom the pages scroll under it. Here, on the list, so it lasts
 * while the page it started on scrolls away; read before the sheets and the pan, which then leave it.
 */
@Composable
internal fun Modifier.selectAcross(view: DocumentView, marks: PageMarks): Modifier {
    val stage = remember { StageViewport() }
    val current by rememberUpdatedState(view)
    return this
        .onPlaced { stage.coordinates = it }
        .pointerInput(marks) {
            val edge = EDGE.toPx()
            val most = MOST_PER_TICK.toPx()
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                var at = down.position
                var dragging = false
                var scrolling = false
                while (true) {
                    // Held still at the edge, a drag still scrolls: it wakes on a tick while the pages
                    // move, not only on a move of the pointer.
                    val event: PointerEvent? = if (scrolling) {
                        withTimeoutOrNull(TICK_MS) { awaitPointerEvent(PointerEventPass.Initial) }
                    } else {
                        awaitPointerEvent(PointerEventPass.Initial)
                    }
                    val change = event?.changes?.firstOrNull { it.id == down.id }
                    if (event != null && (change == null || !change.pressed)) break
                    change?.let { at = it.position }
                    val press = marks.selection.pressed ?: continue
                    if (!dragging && (at - down.position).getDistance() <= viewConfiguration.touchSlop) continue
                    if (!dragging) marks.selection.start(press.page, press.glyph)
                    dragging = true
                    change?.consume()
                    val pull = edgePull(at.y, size.height.toFloat(), edge, most)
                    scrolling = pull != 0f && current.list.dispatchRawDelta(pull) != 0f
                    stage.coordinates?.let { follow(marks, current.scale, it, at) }
                }
                marks.selection.pressed = null
            }
        }
}

/** The selection's end to the glyph nearest [at], on the page under it. */
private fun follow(marks: PageMarks, scale: Float, stage: LayoutCoordinates, at: Offset) {
    val (page, local) = marks.sheets.under(stage, at) ?: return
    val glyph = marks.texts.cached(page)?.nearestGlyph(local.x / scale, local.y / scale) ?: return
    marks.selection.moveTo(page, glyph)
}

/** How far to scroll for a pointer at [y] on a stage [height] high: more the further into the edge, at most [most]. */
internal fun edgePull(y: Float, height: Float, edge: Float, most: Float): Float = when {
    y < edge -> -min(most, (edge - y) / edge * most)
    y > height - edge -> min(most, (y - (height - edge)) / edge * most)
    else -> 0f
}
