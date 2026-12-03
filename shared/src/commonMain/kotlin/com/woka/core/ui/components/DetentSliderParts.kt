package com.woka.core.ui.components

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** The knob's diameter; the track's usable travel is its width less one knob. */
internal val DETENT_KNOB_SIZE = 12.dp

@Immutable
data class DetentSliderColors(
    val track: Color,
    val detent: Color,
    val knob: Color,
    /** Null draws no filled portion — the speed track shows position by knob alone. */
    val fill: Color? = null,
    /** The [DetentMagnet]'s mark; null draws it in [detent]. */
    val mark: Color? = null
)

/**
 * A point on a [DetentSlider] that pulls the knob onto itself: a tap or a drag
 * within [radius] of it calls [onSnap] instead of handing on a fraction. The zoom
 * menu's opening size is the one (R110-003, `.zoom-rail i.opening`) — a point that
 * needs landing on exactly, and a 4 dp dot on a log track is hard to land on.
 *
 * Only the pointer is pulled: a value typed or stepped to passes through it.
 */
@Immutable
data class DetentMagnet(
    val at: Float,
    val onSnap: () -> Unit,
    val radius: Dp = 6.dp
) {
    /** Whether [fraction] lies within [radiusPx] of the mark on a track [usablePx] long. */
    fun holds(fraction: Float, usablePx: Float, radiusPx: Float): Boolean = abs(fraction - at) * usablePx <= radiusPx

    companion object {
        /** Larger than a plain detent, as the prototype draws the opening mark. */
        val MARK_SIZE = 6.dp
    }
}

/**
 * Left edge of a marker of [markerPx] whose centre sits at [fraction] along the
 * usable track. Knob and dots share this, so a dot lines up under the knob instead
 * of drifting by half the size difference.
 */
internal fun markerLeft(trackWidthPx: Int, knobPx: Float, fraction: Float, markerPx: Float): Int {
    val usable = (trackWidthPx - knobPx).coerceAtLeast(0f)
    val centre = knobPx / 2f + fraction * usable
    return (centre - markerPx / 2f).toInt()
}
