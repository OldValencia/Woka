package com.woka.feature.viewer.shell.zoom

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntSize
import com.woka.core.data.ScalePreset
import com.woka.core.ui.components.DetentMagnet
import com.woka.core.ui.components.DetentSlider
import com.woka.core.ui.components.DetentSliderColors
import com.woka.core.ui.components.resetOnRightClick
import com.woka.core.ui.theme.Theme
import com.woka.feature.viewer.shell.percentFromFraction
import com.woka.feature.viewer.shell.presetPercent
import com.woka.feature.viewer.shell.sliderFraction

/**
 * Zoom track. **Logarithmic** — on a linear track the whole useful region below
 * 100% collapses into a tenth of the travel. Fit / Fill / Actual are drawn as
 * detent dots at their current percentages, the same visual language as the 1×
 * detent in PlayerSpeedSlider — which is now literally the same widget.
 *
 * The size the file opened at is the larger accent dot, and a pointer within 6 dp
 * of it lands on it exactly (R110-003): it is where the user most often wants to go
 * back to, and on a log track it is a few pixels wide.
 */
@Composable
internal fun ZoomMenuSlider(
    percent: Int,
    bounds: IntRange,
    container: IntSize,
    native: IntSize,
    /** `SizeMode.enlarge`: the detents sit where the capped presets land (RD-701). */
    enlarge: Boolean,
    onPercent: (Int) -> Unit,
    /** The menu's own reset — the opening size, offset cleared — on a right-click of the track. */
    onReset: () -> Unit,
    /**
     * Where the file opened and the step onto it (R110-003); null in the editor, whose
     * track has no opening size to pull toward.
     */
    openingPercent: Int? = null,
    onOpening: () -> Unit = {}
) {
    val detents = listOf(ScalePreset.Fit, ScalePreset.Fill, ScalePreset.Original).map { preset ->
        sliderFraction(presetPercent(preset, container, native, enlarge), bounds)
    }

    DetentSlider(
        fraction = sliderFraction(percent, bounds),
        colors = DetentSliderColors(
            track = Theme.colors.border,
            detent = Theme.colors.textSecondary.copy(alpha = 0.55f),
            knob = Theme.colors.textPrimary,
            fill = Theme.colors.textPrimary.copy(alpha = 0.55f),
            mark = Theme.colors.accentFolders
        ),
        // Every drag position is committed: the zoom has no cost to re-apply, so
        // the picture tracks the finger. Speed commits on release instead.
        onTap = { onPercent(percentFromFraction(it, bounds)) },
        modifier = Modifier.resetOnRightClick(onReset),
        detents = detents,
        gestureKey = bounds,
        magnet = openingPercent?.let { DetentMagnet(sliderFraction(it, bounds), onOpening) }
    )
}
