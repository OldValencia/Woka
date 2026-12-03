package com.woka.feature.viewer.shell

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.woka.core.ui.theme.Theme

/**
 * End offsets of the toolbar popovers, matching the icon order
 * `Subtitles Volume Settings Fullscreen` in `MediaViewerVideoControls`.
 * They were three magic numbers in three files; a change to the icon order has to
 * be reflected here and nowhere else.
 *
 * Each is its icon's right edge less 24 dp, measured from the window's edge across the
 * bar's 32 dp inset, 12 dp padding, 28 dp buttons and 10 dp gaps (RD-501). [FrameSpeed] is an
 * animation's last slot (`FrameTransportBar`). [CompactVolume] is PiP's bar (RD-601): 10 dp
 * inset, 12 dp padding, the 28 dp exit button and a 6 dp gap, with no settings after it.
 */
object PopoverAnchor {
    val Subtitles: Dp = 134.dp
    val Volume: Dp = 96.dp
    val Settings: Dp = 58.dp
    val FrameSpeed: Dp = 20.dp
    val CompactVolume: Dp = 32.dp
}

/** A popover's bottom over PiP's compact bar: the bar's top (10 + 40 dp) and an 8 dp gap. */
val COMPACT_POPOVER_BOTTOM: Dp = 58.dp

/**
 * How large a popover draws in a PiP window [windowHeight] tall: full size from 480 dp up,
 * 0.65 at 180 dp, linear between — the PiP minimum (244 dp) lands at about 0.72. At full size the volume popover reached the top
 * of a 480 × 270 window over a seek bar a fraction of its height (the author, 2026-11-29).
 */
fun compactPopoverScale(windowHeight: Dp): Float {
    val t = ((windowHeight - 180.dp) / (480.dp - 180.dp)).coerceIn(0f, 1f)
    return 0.65f + 0.35f * t
}

/**
 * A popover docked above its toolbar icon. The volume, subtitle and settings
 * overlays were byte-identical scaffolds around their own content — same fade,
 * same alignment box, same scrim card, same hover reporting.
 *
 * Domain conditions ("no video", "no subtitles at all") stay in the callers: this
 * knows only how a popover looks, not when one is meaningful.
 *
 * [width] is null for the volume popover, which sizes to its content because the
 * optional audio-track list docks onto its side.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun ToolbarPopover(
    isVisible: Boolean,
    endPadding: Dp,
    bottomPadding: Dp,
    alignment: Alignment,
    onHover: (Boolean) -> Unit,
    width: Dp? = Theme.viewer.popoverWidth,
    /** Below 1 in a small PiP window, shrinking toward the icon it is docked above. */
    scale: Float = 1f,
    /** `Theme.viewer.dropUpScrim` for the video bar's three drop-ups (R110-003). */
    scrim: Color = Theme.viewer.popoverScrim,
    content: @Composable () -> Unit
) {
    // Fade only — a vertical slide made the popover briefly overlap the toolbar
    // icons during the transition, which re-fired Enter/Exit and flickered it.
    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize()
    ) {
        Box(contentAlignment = alignment) {
            Box(
                modifier = Modifier
                    .padding(end = endPadding, bottom = bottomPadding)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(1f, 1f)
                    }
                    .then(if (width != null) Modifier.width(width) else Modifier)
                    .background(scrim, RoundedCornerShape(Theme.viewer.cornerRadius))
                    .padding(Theme.viewer.popoverPadding)
                    .onPointerEvent(PointerEventType.Enter) { onHover(true) }
                    .onPointerEvent(PointerEventType.Exit) { onHover(false) }
            ) {
                content()
            }
        }
    }
}
