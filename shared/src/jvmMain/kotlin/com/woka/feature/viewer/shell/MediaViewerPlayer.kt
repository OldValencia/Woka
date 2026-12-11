package com.woka.feature.viewer.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.woka.core.data.MediaItem
import com.woka.core.ui.components.frames.FRAME_STRIP_WIDTH
import com.woka.feature.viewer.shell.frames.FrameStripModel
import com.woka.feature.viewer.shell.frames.rememberViewerFrameTransport

@Composable
fun MediaViewerPlayer(
    modifier: Modifier,
    state: MediaViewerState,
    media: ViewerMedia?,
    mediaItems: List<MediaItem>,
    activeItem: MediaItem?,
    mediaVolume: Float,
    chrome: ViewerChromeState,
    actions: ViewerActions,
    showInfoDialog: Boolean,
    onShowInfoDialogChange: (Boolean) -> Unit,
    onVolumeChange: (Float) -> Unit,
    /** Sound boost, as stored — read by the volume popover and the speaker's wheel. */
    soundBoost: Boolean = false,
    onSoundBoostChange: (Boolean) -> Unit = {},
    onSizeModeChange: (SizeMode) -> Unit,
    onToggleFullscreen: () -> Unit,
    thumbnails: ViewerThumbnails,
    strip: FrameStripModel = FrameStripModel(),
    /** Something is drawn over this viewer, so its animation must stand still. */
    isFrozen: Boolean = false
) {
    Box(modifier = modifier) {
        val hasCarousel = chrome.isCarouselEnabled && mediaItems.size > 1 && !chrome.isFullscreen
        val bottomOverlayPadding = if (state.isUiVisible) {
            if (hasCarousel) 170.dp else 90.dp
        } else 0.dp
        // Subtitles sit low near the bottom; they only lift enough to clear the
        // control bar (or carousel) while the UI is showing.
        val subtitleBottomPadding = if (state.isUiVisible) {
            if (hasCarousel) 180.dp else 100.dp
        } else 40.dp
        // The strip owns the left edge while it is up, so the Prev arrow — which
        // is anchored there too — steps aside rather than sitting under it.
        val showStrip = !strip.isSingle && state.isUiVisible && !state.contents
        val navStartInset = if (showStrip) FRAME_STRIP_WIDTH else 0.dp

        // An animation's frames are not new pictures arriving, so the crossfade is keyed
        // on the file rather than on the poster it happens to be showing right now.
        val contentKey = if (strip.isAnimated) state.currentId else media?.poster ?: state.currentId
        val frameTransport = rememberViewerFrameTransport(state, strip)

        MediaViewerPlayerStage(
            state = state,
            media = media,
            activeItem = activeItem,
            mediaItems = mediaItems,
            contentKey = contentKey,
            chrome = chrome,
            actions = actions,
            subtitleBottomPadding = subtitleBottomPadding,
            navStartInset = navStartInset,
            frameTransport = frameTransport,
            thumbnails = thumbnails,
            mediaVolume = mediaVolume,
            onVolumeChange = onVolumeChange,
            soundBoost = soundBoost,
            onSizeModeChange = onSizeModeChange,
            onToggleFullscreen = onToggleFullscreen
        )

        MediaViewerPlayerFrames(
            state = state,
            strip = strip,
            activeItem = activeItem,
            thumbnails = thumbnails,
            showStrip = showStrip,
            bottomPadding = bottomOverlayPadding,
            isFrozen = isFrozen,
            transport = frameTransport
        )

        MediaViewerPlayerOverlays(
            state = state,
            media = media,
            activeItem = activeItem,
            mediaVolume = mediaVolume,
            bottomPadding = bottomOverlayPadding,
            showInfoDialog = showInfoDialog,
            onShowInfoDialogChange = onShowInfoDialogChange,
            onVolumeChange = onVolumeChange,
            soundBoost = soundBoost,
            onSoundBoostChange = onSoundBoostChange,
            framePlaying = if (strip.isAnimated) state.isFramePlaying else null,
            frameTransport = frameTransport,
            onEditChapters = actions.onEditChapters
        )
    }
}
