package com.woka.feature.viewer.video

import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.Dp
import com.woka.core.ui.components.frames.FrameTransport
import com.woka.feature.viewer.shell.PopoverAnchor
import com.woka.feature.viewer.shell.ToolbarPopover

/**
 * An animation's speed (RD-501): its own 0.25–5× track ([FrameSpeedSlider]) over the
 * animation's own value, docked above the bar's last slot.
 */
@Composable
fun FrameSpeedPopover(
    isVisible: Boolean,
    transport: FrameTransport,
    bottomPadding: Dp,
    alignment: Alignment,
    onHover: (Boolean) -> Unit,
    speedControl: FrameSpeedControl? = null
) {
    ToolbarPopover(
        isVisible = isVisible,
        endPadding = PopoverAnchor.FrameSpeed,
        bottomPadding = bottomPadding,
        alignment = alignment,
        onHover = onHover
    ) {
        FrameSpeedSlider(speedControl ?: FrameSpeedControl(transport.speed, { transport.speed = it }))
    }
}
