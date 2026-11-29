package com.woka.feature.viewer.pip

import androidx.compose.ui.unit.IntSize
import java.awt.Dimension
import java.awt.Rectangle
import kotlin.math.max
import kotlin.math.roundToInt

/** The part of the PiP window a resize grabbed: four corners, four sides (RD-601). */
enum class PipEdge(val left: Boolean, val top: Boolean, val right: Boolean, val bottom: Boolean) {
    N(false, true, false, false),
    NE(false, true, true, false),
    E(false, false, true, false),
    SE(false, false, true, true),
    S(false, false, false, true),
    SW(true, false, false, true),
    W(true, false, false, false),
    NW(true, true, false, false)
}

/**
 * Width over height of the media in PiP, 16:9 while it is unknown — the one ratio both
 * `pipBounds` and a resize use, so entering PiP and dragging its edge agree.
 */
fun pipAspect(nativeSize: IntSize): Float =
    if (nativeSize.width > 0 && nativeSize.height > 0) {
        nativeSize.width.toFloat() / nativeSize.height
    } else {
        16f / 9f
    }

/**
 * [start] resized by a pointer that moved [dx], [dy] since it grabbed [edge] (RD-601,
 * "Resizing, specified"). Device pixels, as `pipBounds` uses.
 *
 * A corner moves both sides and the opposite corner stays. A left or right side moves the
 * width, keeping the opposite side and the top edge; a top or bottom side moves the height,
 * keeping the opposite side and the left edge. With a [ratio] (width / height) the
 * other axis follows: from a corner or a vertical side the height follows the width
 * downward, from a horizontal side the width follows the height rightward. A null
 * [ratio] is free, and only the dragged axes move.
 *
 * Held at [min]: each axis when free; when locked, the smallest size at the ratio that
 * covers it — 9:16 against 434 × 244 is 434 × 772, so a portrait film keeps the width
 * the compact transport and its seek bar need. The anchored corner or
 * side stays put through the clamp. **No maximum, no clamp on position:** a resize may
 * grow past the work area and onto another monitor (decided during step 1).
 */
fun resizedBounds(
    start: Rectangle,
    edge: PipEdge,
    dx: Int,
    dy: Int,
    ratio: Float?,
    min: Dimension
): Rectangle {
    val draggedWidth = when {
        edge.right -> start.width + dx
        edge.left -> start.width - dx
        else -> start.width
    }
    val draggedHeight = when {
        edge.bottom -> start.height + dy
        edge.top -> start.height - dy
        else -> start.height
    }
    val size = if (ratio == null) {
        Dimension(max(draggedWidth, min.width), max(draggedHeight, min.height))
    } else {
        lockedSize(edge, draggedWidth, draggedHeight, ratio, min)
    }
    val x = if (edge.left) start.x + start.width - size.width else start.x
    val y = if (edge.top) start.y + start.height - size.height else start.y
    return Rectangle(x, y, size.width, size.height)
}

/**
 * The locked size, worked out as a width: from a horizontal side the dragged height
 * converts to one first. The width floor is whichever of [min]'s sides binds at
 * [aspect], and the height comes from the unrounded width so the floor's height is
 * never rounded below `min.height`.
 */
private fun lockedSize(
    edge: PipEdge,
    draggedWidth: Int,
    draggedHeight: Int,
    aspect: Float,
    min: Dimension
): Dimension {
    val horizontalSide = !edge.left && !edge.right
    val wanted = if (horizontalSide) draggedHeight * aspect else draggedWidth.toFloat()
    val floor = max(min.width.toFloat(), min.height * aspect)
    val width = max(wanted, floor)
    return Dimension(width.roundToInt(), (width / aspect).roundToInt())
}
