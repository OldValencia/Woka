package com.woka.feature.viewer.shell

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.woka.core.data.CarouselVisibility
import com.woka.core.data.MediaItem
import com.woka.core.ui.components.WokaSpinner
import com.woka.core.ui.components.frames.FrameTransport
import com.woka.core.ui.theme.Theme
import com.woka.feature.viewer.document.DocumentStage

/**
 * The viewer's main area and its toolbar, or a spinner until there is something to show.
 * Out of [MediaViewerPlayer] for room (R111-120), which also put a PDF's stage here.
 */
@Composable
internal fun BoxScope.MediaViewerPlayerStage(
    state: MediaViewerState,
    media: ViewerMedia?,
    activeItem: MediaItem?,
    mediaItems: List<MediaItem>,
    contentKey: Any,
    chrome: ViewerChromeState,
    actions: ViewerActions,
    subtitleBottomPadding: Dp,
    navStartInset: Dp,
    frameTransport: FrameTransport?,
    thumbnails: ViewerThumbnails,
    mediaVolume: Float,
    onVolumeChange: (Float) -> Unit,
    soundBoost: Boolean,
    onSizeModeChange: (SizeMode) -> Unit,
    onToggleFullscreen: () -> Unit
) {
    if (media != null) {
        // A PDF reads as a scroll of pages (R111-120); its poster stays the carousel's.
        if (activeItem is MediaItem.Document) {
            DocumentStage(activeItem.file, state, onSizeModeChange)
        } else {
            MediaViewerContent(
                media = media,
                contentKey = contentKey,
                animationDirection = state.animationDirection,
                transform = ViewerTransform(state.sizeMode, state.offsetX, state.offsetY),
                actions = actions,
                bottomPadding = subtitleBottomPadding,
                onSizeModeChange = onSizeModeChange,
                onOffsetChange = { x, y -> state.offsetX = x; state.offsetY = y },
                onEffectiveScaleChange = { state.scale = it },
                onMetricsChange = { container, native ->
                    state.containerSize = container
                    state.nativeSize = native
                },
                onZoomHud = { state.zoomHudEvent.raise() },
                onPlayPause = { state.playPauseEvent.raise() },
                onToggleFullscreen = onToggleFullscreen,
                ambientFill = chrome.isFullscreen && chrome.ambientFill
            )
        }
        MediaViewerToolbar(
            currentId = state.currentId,
            mediaItems = mediaItems,
            media = media,
            isVisible = state.isUiVisible || chrome.carouselMode == CarouselVisibility.ALWAYS_ON,
            chrome = chrome,
            hover = state.hover,
            backdrop = BackdropTransform(state.scale, state.offsetX, state.offsetY),
            onPrev = {
                val idx = mediaItems.indexOfFirst { it.file.absolutePath == state.currentId }
                if (idx > 0) {
                    state.animationDirection = -1; state.currentId = mediaItems[idx - 1].file.absolutePath
                }
            },
            onNext = {
                val idx = mediaItems.indexOfFirst { it.file.absolutePath == state.currentId }
                if (idx in 0 until mediaItems.lastIndex) {
                    state.animationDirection = 1; state.currentId = mediaItems[idx + 1].file.absolutePath
                }
            },
            onSelectMedia = { state.animationDirection = 0; state.currentId = it },
            thumbnails = thumbnails,
            mediaVolume = mediaVolume,
            onVolumeChange = onVolumeChange,
            soundBoost = soundBoost,
            onToggleFullscreen = onToggleFullscreen,
            navStartInset = navStartInset,
            frameTransport = frameTransport
        )
    } else {
        // Was Material's indicator, which without a MaterialTheme resolved to
        // the default Material purple. This sits on the media backdrop, so it
        // takes the on-scrim foreground like every other mark drawn there.
        WokaSpinner(
            modifier = Modifier.align(Alignment.Center),
            diameter = 40.dp,
            color = Theme.viewer.onScrim,
            strokeWidth = 3.dp
        )
    }
}
