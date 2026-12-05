package com.woka.feature.viewer.video

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.woka.core.ui.components.DetentSlider
import com.woka.core.ui.components.DetentSliderColors
import com.woka.core.ui.components.frames.FrameSpeedScale
import com.woka.core.ui.components.resetOnRightClick
import com.woka.core.ui.theme.Theme

data class FrameSpeedControl(
    val speed: Float,
    val onPreview: (Float) -> Unit,
    val onSettle: () -> Unit = {}
)

/**
 * An animation's speed (RD-501): the film's header and track, on the animation's own scale
 * — 0.25–5×, 1× at the centre, pulled onto 0.5 / 0.75 / 1 / 1.25 / 1.5 / 2 / 3 / 4 / 5×
 * ([FrameSpeedScale]). Unlike the film's, a drag is heard at once: the clock only reads a
 * number, there is no audio graph to rebuild per step. A right-click goes back to 1×.
 */
@Composable
internal fun FrameSpeedSlider(control: FrameSpeedControl) {
    val current by rememberUpdatedState(control)
    DisposableEffect(Unit) {
        // Hover can dismiss the popover while the pointer is still dragging outside it.
        onDispose { current.onSettle() }
    }
    fun settle(speed: Float) {
        current.onPreview(speed)
        current.onSettle()
    }
    Column {
        PlayerSpeedHeader(control.speed)
        DetentSlider(
            fraction = FrameSpeedScale.fractionOf(control.speed),
            colors = DetentSliderColors(
                track = Theme.viewer.onScrimHover,
                detent = Theme.viewer.onScrimBorder,
                knob = Theme.viewer.onScrim
            ),
            onTap = { settle(FrameSpeedScale.speedAt(it)) },
            modifier = Modifier.testTag("frame-speed-slider").resetOnRightClick { settle(1f) },
            detents = FrameSpeedScale.DETENTS.map(FrameSpeedScale::fractionOf),
            onDrag = { current.onPreview(FrameSpeedScale.speedAt(it)) },
            onDragEnd = { current.onSettle() }
        )
    }
}
