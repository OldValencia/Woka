package com.woka.feature.viewer.pip

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.isAltPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowState
import java.awt.Cursor
import java.awt.Dimension
import java.awt.Frame
import java.awt.MouseInfo
import kotlin.math.roundToInt

/**
 * `PIP_MIN_WIDTH` × `PIP_MIN_HEIGHT` in `fullscreen.js` (RD-601). 434 × 244 is the author's
 * pick on a 100 % display (2026-11-29): the smallest size at which the seek bar's chapter
 * sections still read and its frame preview clears the transport. At the earlier 320 × 180
 * the preview's title and time covered the bar's own time labels.
 */
private const val PIP_MIN_WIDTH_DP = 434
private const val PIP_MIN_HEIGHT_DP = 244

/** `.pip-resize` in `viewer.css`: 16 dp corner squares, 6 dp side strips between them. */
private val CORNER = 16.dp
private val SIDE = 6.dp

/**
 * PiP's own resize, from any corner or side (RD-601). Windows' resize is switched off for
 * this window: it cannot keep a ratio, and two mechanisms on the same edges would fight.
 *
 * Drawn under the pill and the transport, so a control wins where the two overlap, and
 * over the media surface, whose `pipWindowDraggable` would otherwise move the window
 * instead. [ratio] is the film's width over height; Alt held frees it, read on every move
 * so pressing or releasing it mid-drag switches at once.
 */
@Composable
fun BoxScope.PipResizeHandles(window: Frame, state: WindowState, ratio: () -> Float?) {
    PipEdge.entries.forEach { edge ->
        Box(
            Modifier
                .align(edge.alignment())
                .zone(edge)
                .pointerHoverIcon(PointerIcon(Cursor(edge.cursor())))
                .pointerInput(edge, window) { resizeOnDrag(window, state, edge, ratio) }
        )
    }
}

/**
 * Screen coordinates from `MouseInfo` and the frame's bounds at the press, as
 * `pipWindowDraggable` does: the window moves and resizes under the pointer, so the
 * pointer's local position says nothing about how far the hand travelled. Every event
 * is consumed, so neither the window drag nor the tap below sees the gesture.
 */
private suspend fun PointerInputScope.resizeOnDrag(
    window: Frame,
    state: WindowState,
    edge: PipEdge,
    ratio: () -> Float?
) {
    awaitEachGesture {
        val down = awaitFirstDown()
        down.consume()
        val startMouse = MouseInfo.getPointerInfo().location
        val startBounds = window.bounds
        val scale = scaleOf(window)
        val min = Dimension((PIP_MIN_WIDTH_DP * scale).roundToInt(), (PIP_MIN_HEIGHT_DP * scale).roundToInt())
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            event.changes.forEach { it.consume() }
            if (!change.pressed) break
            val mouse = MouseInfo.getPointerInfo().location
            val locked = if (event.keyboardModifiers.isAltPressed) null else ratio()
            window.bounds = resizedBounds(startBounds, edge, mouse.x - startMouse.x, mouse.y - startMouse.y, locked, min)
        }
        syncState(window, state)
    }
}

private fun Modifier.zone(edge: PipEdge): Modifier = when (edge) {
    PipEdge.N, PipEdge.S -> fillMaxWidth().padding(horizontal = CORNER).height(SIDE)
    PipEdge.E, PipEdge.W -> fillMaxHeight().padding(vertical = CORNER).width(SIDE)
    else -> size(CORNER)
}

private fun PipEdge.alignment(): Alignment = when (this) {
    PipEdge.N -> Alignment.TopCenter
    PipEdge.NE -> Alignment.TopEnd
    PipEdge.E -> Alignment.CenterEnd
    PipEdge.SE -> Alignment.BottomEnd
    PipEdge.S -> Alignment.BottomCenter
    PipEdge.SW -> Alignment.BottomStart
    PipEdge.W -> Alignment.CenterStart
    PipEdge.NW -> Alignment.TopStart
}

private fun PipEdge.cursor(): Int = when (this) {
    PipEdge.N -> Cursor.N_RESIZE_CURSOR
    PipEdge.NE -> Cursor.NE_RESIZE_CURSOR
    PipEdge.E -> Cursor.E_RESIZE_CURSOR
    PipEdge.SE -> Cursor.SE_RESIZE_CURSOR
    PipEdge.S -> Cursor.S_RESIZE_CURSOR
    PipEdge.SW -> Cursor.SW_RESIZE_CURSOR
    PipEdge.W -> Cursor.W_RESIZE_CURSOR
    PipEdge.NW -> Cursor.NW_RESIZE_CURSOR
}
