package com.woka.feature.viewer.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import com.woka.core.data.MediaItem
import com.woka.core.ui.theme.Theme
import com.woka.feature.viewer.video.engine.VideoPlayerState
import com.woka.feature.viewer.video.rememberResultClock

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun Modifier.mediaViewerPlayerModifier(
    state: MediaViewerState,
    videoState: VideoPlayerState?,
    mediaItems: List<MediaItem>,
    mediaVolume: Float,
    isFullscreen: Boolean,
    focusRequester: FocusRequester,
    onClose: (String) -> Unit,
    copyAction: () -> Unit,
    infoAction: () -> Unit,
    onSizeModeChange: (SizeMode) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleFullscreen: () -> Unit,
    soundBoost: Boolean = false
): Modifier {
    // A cut film steps on the result's timeline, as its slider reads (RD-501).
    val clock = rememberResultClock(videoState)
    return this
        .fillMaxSize()
        .clipToBounds()
        .background(if (isFullscreen) Color.Black else Theme.colors.background)
        .onPointerEvent(PointerEventType.Move) {
            state.lastInteractionTime = System.currentTimeMillis()
            state.isUiVisible = true
        }
        .focusRequester(focusRequester)
        .focusable()
        // A PDF's keys first, as the window-wide hook takes them (R111-103, R111-129).
        .onPreviewKeyEvent { documentKey(state, it) }
        .mediaViewerKeyHandler(
            currentId = state.currentId,
            mediaItems = mediaItems,
            videoState = videoState,
            mediaVolume = mediaVolume,
            onClose = { onClose(state.currentId) },
            onSkip = { dir -> state.skipDirection = dir; state.skipEvent.raise() },
            onNavigate = { dir, newId -> state.animationDirection = dir; state.currentId = newId },
            onVolumeChange = onVolumeChange,
            onPlayPause = { state.playPauseEvent.raise() },
            onCopy = copyAction,
            onInfo = infoAction,
            onZoom = { key -> state.applyZoomKey(key, onSizeModeChange) },
            // A row of a PDF's pages at a time, from the row's first page (R111-120).
            onStepFrame = { step ->
                val from = state.frameIndex - state.frameIndex % state.pageStride
                state.frameIndex = (from + step * state.pageStride).coerceIn(0, state.frameCount - 1)
            },
            onToggleFullscreen = onToggleFullscreen,
            soundBoost = soundBoost,
            onFrameKey = { dir -> state.stepOneFrame(videoState, clock, dir) },
            original = { state.offeredOriginal() },
            onScrollLine = { dir -> state.lineDirection = dir; state.lineEvent.raise() }
        )
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) if (awaitPointerEvent().type == PointerEventType.Press) focusRequester.requestFocus()
            }
        }
}
