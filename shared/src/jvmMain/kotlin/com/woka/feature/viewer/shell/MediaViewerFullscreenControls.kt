package com.woka.feature.viewer.shell

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntSize
import com.woka.feature.viewer.shell.zoom.SizeControl

/**
 * The fullscreen/PiP window's row (`.focus-view`): size | PiP. Info and Edit are
 * **not** here: this window has no file open in the sense they mean, and both were
 * wired to no-op lambdas — buttons that looked live and did nothing. The carousel
 * button went the same way in RD-601: in this window it was an inert eye that only
 * explained itself in a tooltip.
 *
 * In PiP the pill is the PiP button alone (`.pip-view .size-part` hidden): the size
 * control took a third of a 480 dp window.
 */
@Composable
fun MediaViewerFullscreenControls(
    sizeMode: SizeMode,
    containerSize: IntSize,
    nativeSize: IntSize,
    onSizeModeChange: (SizeMode) -> Unit,
    onOffsetReset: () -> Unit,
    isPipWindow: Boolean,
    onTogglePipWindow: () -> Unit,
    /** The size the film opened at, as in the windowed viewer's menu (R110-003). */
    opening: SizeMode? = null,
    modifier: Modifier = Modifier
) {
    MediaViewerControlsContainer(modifier) {
        if (!isPipWindow) {
            SizeControl(
                sizeMode, containerSize, nativeSize, onSizeModeChange, onOffsetReset,
                onRecentre = onOffsetReset,
                opening = opening
            )

            PillDivider()
        }

        PipWindowButton(isPipWindow, onTogglePipWindow)
    }
}
