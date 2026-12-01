package com.woka.feature.editor.shell

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.woka.feature.editor.engine.video.ZOOM_NOTCH
import java.awt.Cursor
import kotlin.math.abs
import kotlin.math.pow

/** What a press on the strip takes hold of. */
internal sealed interface GifStripTarget {
    data class Edge(val isStart: Boolean) : GifStripTarget
    data object Body : GifStripTarget
    data object Outside : GifStripTarget
}

/** How far from a handle's centre a press still takes the edge. */
private val EDGE_REACH = 9.dp

/** Pointer travel before a press on the selection becomes a move rather than a scrub. */
private val MOVE_SLOP = 3.dp

/** How often an edge held past the strip's side steps the view along. */
private const val SCROLL_TICK_MS = 16L

internal fun GifRangeState.targetAt(x: Float, width: Float, reachPx: Float): GifStripTarget {
    val from = view.fractionAt(range.startMs) * width
    val to = view.fractionAt(range.endMs) * width
    val nearest = if (abs(x - from) <= abs(x - to)) from else to
    return when {
        abs(x - nearest) <= reachPx -> GifStripTarget.Edge(isStart = nearest == from)
        x > from && x < to -> GifStripTarget.Body
        else -> GifStripTarget.Outside
    }
}

/**
 * The strip under the hand (ME-296 rework; prototype `#dialogs/gif`): a handle drags its edge,
 * and held past the strip's side keeps scrolling the view; a drag inside the selection moves
 * it whole, a click there scrubs; anywhere else scrubs. The wheel is the editor timeline's
 * (RD-301): Ctrl zooms around the pointer, sideways — or Shift — pans, and a plain wheel is left
 * to the dialog's own scroll.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun Modifier.gifStripInput(state: GifRangeState, onSeek: (Long) -> Unit): Modifier {
    val seek by rememberUpdatedState(onSeek)
    var hover by remember { mutableStateOf<GifStripTarget>(GifStripTarget.Outside) }
    val icon = when (hover) {
        is GifStripTarget.Edge -> PointerIcon(Cursor(Cursor.E_RESIZE_CURSOR))
        GifStripTarget.Body -> PointerIcon.Hand
        GifStripTarget.Outside -> PointerIcon.Crosshair
    }
    return pointerHoverIcon(icon)
        .onPointerEvent(PointerEventType.Move) { event ->
            hover = state.targetAt(event.changes.first().position.x, size.width.toFloat(), EDGE_REACH.toPx())
        }
        .onPointerEvent(PointerEventType.Scroll) { event ->
            val change = event.changes.first()
            val delta = change.scrollDelta
            val width = size.width.toFloat().coerceAtLeast(1f)
            when {
                abs(delta.x) > abs(delta.y) -> state.pan((delta.x * 0.1f * state.view.durationMs).toLong())
                event.keyboardModifiers.isCtrlPressed ->
                    state.zoom(ZOOM_NOTCH.pow(delta.y).toDouble(), state.view.timeAt(change.position.x / width))
                else -> return@onPointerEvent
            }
            change.consume()
        }
        .pointerInput(state) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val width = size.width.toFloat().coerceAtLeast(1f)
                val target = state.targetAt(down.position.x, width, EDGE_REACH.toPx())
                val pressedAt = state.view.timeAt(down.position.x / width)
                val offset = pressedAt - state.range.startMs
                var x = down.position.x
                var moved = false
                down.consume()
                if (target == GifStripTarget.Outside) seek(pressedAt)
                while (true) {
                    val event = withTimeoutOrNull(SCROLL_TICK_MS) { awaitPointerEvent() }
                    if (event != null) {
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        x = change.position.x
                        change.consume()
                        moved = moved || abs(x - down.position.x) > MOVE_SLOP.toPx()
                    } else if (target !is GifStripTarget.Edge || x in 0f..width) {
                        continue
                    } else {
                        state.scrollTowards((if (x < 0) x else x - width) / width)
                    }
                    val at = state.view.timeAt((x / width).coerceIn(0f, 1f))
                    when (target) {
                        is GifStripTarget.Edge -> seek(state.moveEdge(target.isStart, at))
                        GifStripTarget.Body -> if (moved) seek(state.moveRange(at - offset))
                        GifStripTarget.Outside -> seek(at)
                    }
                }
                if (target == GifStripTarget.Body && !moved) seek(pressedAt)
            }
        }
}
