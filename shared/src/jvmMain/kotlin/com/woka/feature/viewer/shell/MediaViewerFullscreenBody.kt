package com.woka.feature.viewer.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.WindowState
import com.woka.app.collectField
import com.woka.core.data.SettingsRepository
import com.woka.feature.viewer.pip.PipCornerFlash
import com.woka.feature.viewer.pip.PipManager
import com.woka.feature.viewer.pip.PipResizeHandles
import com.woka.feature.viewer.pip.PipWindowMode
import com.woka.feature.viewer.pip.pipAspect
import com.woka.feature.viewer.pip.pipWindowDraggable
import com.woka.feature.viewer.video.engine.VideoPlayerState

/**
 * What the fullscreen/PiP window draws: the black field, the media, PiP's resize
 * handles and the chrome over them. Split out of [MediaViewerFullscreenWindow] for
 * RD-601, which put that file at the size ceiling; the window keeps its own wiring
 * (key preview, focus, the PiP mode) and this keeps the layers and their order.
 *
 * The hover and chrome-visibility state moved here with the layers that read them —
 * nothing in the window used either.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun FrameWindowScope.MediaViewerFullscreenBody(
    windowState: WindowState,
    pipMode: PipWindowMode,
    videoState: VideoPlayerState?,
    settingsRepo: SettingsRepository,
    hover: PopoverHoverState,
    zoomHud: ViewerEvent,
    onSizeModeChange: (SizeMode) -> Unit
) {
    PopoverHoverEffect(hover)
    val chrome = rememberChromeVisibility(videoState, hover)
    // Mapped rather than collected whole: the volume writes the settings on every step.
    val opening by settingsRepo.collectField { startSizeMode(it, PipManager.activeItem) }

    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .onPointerEvent(PointerEventType.Move) { chrome.poke() }
            .releasePinnedOnPress(hover)
            // Not while the window is PiP-sized: a small floating window is
            // something you aim at, and an invisible pointer over it is a
            // window you cannot grab.
            .hideCursorWhen(!chrome.isVisible && !pipMode.isPip)
    ) {

        val fsBottomOverlayPadding = if (chrome.isVisible) 90.dp else 0.dp
        val fsSubtitleBottomPadding = if (chrome.isVisible) 72.dp else 40.dp

        MediaViewerFullscreenSurface(
            modifier = Modifier.fillMaxSize().pipWindowDraggable(window),
            videoState = videoState,
            subtitleBottomPadding = fsSubtitleBottomPadding,
            settingsRepo = settingsRepo,
            onSizeModeChange = onSizeModeChange,
            onZoomHud = { zoomHud.raise() }
        )

        // Over the surface, whose window drag would take the press otherwise, and
        // under the chrome, so a control wins where the two overlap (RD-601).
        if (pipMode.isPip) {
            PipResizeHandles(window, windowState) { pipAspect(PipManager.nativeSize) }
        }

        // Shows the corners to grab, so only where there are corners to grab: on each
        // entry into PiP, not on opening fullscreen (the author, 2026-11-29).
        if (pipMode.isPip) PipCornerFlash()

        ZoomHudOverlay(
            event = zoomHud,
            label = "${PipManager.sizeMode.percentIn(
                PipManager.containerSize,
                PipManager.nativeSize
            )}%"
        )

        MediaViewerFullscreenOverlays(
            videoState = videoState,
            hover = hover,
            isUiVisible = chrome.isVisible,
            isPipWindow = pipMode.isPip,
            bottomPadding = fsBottomOverlayPadding,
            settingsRepo = settingsRepo,
            onExitFullscreen = { PipManager.closePip(returnToMain = true) }
        )

        MediaViewerFullscreenTopControls(
            isUiVisible = chrome.isVisible,
            isPipWindow = pipMode.isPip,
            onTogglePipWindow = pipMode.toggle,
            onSizeModeChange = onSizeModeChange,
            opening = opening
        )
    }
}
