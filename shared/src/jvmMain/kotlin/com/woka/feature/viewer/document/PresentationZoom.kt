package com.woka.feature.viewer.document

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.IntSize
import com.woka.core.data.ScalePreset
import com.woka.core.pdf.PdfPageSize
import com.woka.feature.viewer.shell.SizeMode
import com.woka.feature.viewer.shell.percentIn
import com.woka.feature.viewer.shell.sizeModeFor
import com.woka.feature.viewer.shell.stepDown
import com.woka.feature.viewer.shell.stepUp
import com.woka.feature.viewer.shell.zoomBounds
import kotlin.math.roundToInt

/**
 * A presentation's zoom (1.1.2, `#viewer/pdf-present-zoom`): the viewer's sizes for one page on the
 * whole screen, Fit when it starts and forgotten when it ends. [container] is the screen and
 * [native] the page in view at Actual, both in px, as the pill reckons them; [menuOpen] while the
 * pill's menu is; [recentred] counts the sizes picked, which put the page back at its top.
 */
@Stable
internal class PresentationZoom {
    var mode by mutableStateOf<SizeMode>(SizeMode.Preset(ScalePreset.Fit))
    var container by mutableStateOf(IntSize.Zero)
    var native by mutableStateOf(IntSize.Zero)
    var menuOpen by mutableStateOf(false)
    var recentred by mutableIntStateOf(0)

    /** Px per point for [size] on a screen [stage] px at [density]. */
    fun scaleOf(size: PdfPageSize, stage: IntSize, density: Float): Float =
        pointScale(shownFraction(mode, stage, nativeOf(size, density)), density)

    /** One geometric step in or out, as the pill's − and + and Ctrl + wheel take it. */
    fun step(inward: Boolean) {
        val bounds = zoomBounds(container, native)
        val percent = mode.percentIn(container, native)
        mode = sizeModeFor(if (inward) stepUp(percent, bounds) else stepDown(percent, bounds), container, native)
    }

    fun fit() {
        mode = SizeMode.Preset(ScalePreset.Fit)
        recentred++
    }
}

/** [size] at Actual, in px. */
internal fun nativeOf(size: PdfPageSize, density: Float): IntSize = IntSize(
    (size.widthPt * DP_PER_POINT * density).roundToInt(),
    (size.heightPt * DP_PER_POINT * density).roundToInt()
)

/** Ctrl + = or +, Ctrl + −, Ctrl + 0 (⌘ too): in, out, Fit; whether [event] was one. */
internal fun presentationZoomKey(event: KeyEvent, zoom: PresentationZoom): Boolean {
    if (!event.isCtrlPressed && !event.isMetaPressed) return false
    val act: () -> Unit = when (event.key) {
        Key.Equals, Key.Plus, Key.NumPadAdd -> { { zoom.step(inward = true) } }
        Key.Minus, Key.NumPadSubtract -> { { zoom.step(inward = false) } }
        Key.Zero, Key.NumPad0 -> zoom::fit
        else -> return false
    }
    if (event.type == KeyEventType.KeyDown) act()
    return true
}

/** Ctrl + wheel zooms a notch a step; read at the initial pass, so the page never scrolls on it. */
internal fun Modifier.presentationWheelZoom(zoom: PresentationZoom): Modifier = pointerInput(zoom) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.type != PointerEventType.Scroll) continue
            if (!event.keyboardModifiers.isCtrlPressed && !event.keyboardModifiers.isMetaPressed) continue
            val notch = event.changes.first().scrollDelta.y
            if (notch != 0f) zoom.step(inward = notch < 0f)
            event.changes.forEach { it.consume() }
        }
    }
}

/**
 * A primary click turns the page with [onTurn]; a press that drags moves a page larger than the
 * screen, by [down] and [across], and turns nothing. A click the controls took turns nothing.
 */
internal fun Modifier.presentationPointer(down: ScrollState, across: ScrollState, onTurn: () -> Unit): Modifier =
    pointerInput(down, across, onTurn) {
        awaitEachGesture {
            val press = awaitFirstDown()
            val primary = currentEvent.buttons.isPrimaryPressed
            var dragging = false
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == press.id } ?: break
                if (!change.pressed) {
                    if (primary && !dragging && !change.isConsumed) onTurn()
                    break
                }
                val pannable = down.maxValue > 0 || across.maxValue > 0
                if (!dragging && pannable && (change.position - press.position).getDistance() > viewConfiguration.touchSlop) dragging = true
                if (dragging) {
                    val moved = change.positionChange()
                    down.dispatchRawDelta(-moved.y)
                    across.dispatchRawDelta(-moved.x)
                    change.consume()
                }
            }
        }
    }
