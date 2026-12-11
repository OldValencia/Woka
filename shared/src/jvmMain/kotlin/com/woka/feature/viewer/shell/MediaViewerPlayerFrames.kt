package com.woka.feature.viewer.shell

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.woka.app.AppDependencies
import com.woka.core.data.MediaItem
import com.woka.core.ui.components.frames.FrameTransport
import com.woka.feature.viewer.shell.frames.FramePauseRequestEffect
import com.woka.feature.viewer.shell.frames.FramePlaybackEffect
import com.woka.feature.viewer.shell.frames.StreamedFramesEffect
import com.woka.core.ui.components.frames.FrameStrip
import com.woka.core.ui.components.frames.rememberEditedFrames
import com.woka.feature.viewer.shell.frames.FrameStripModel
import com.woka.feature.viewer.document.DocumentDependencies
import com.woka.feature.viewer.document.nightPreview

/**
 * Everything in the player that is about a file holding **more than one picture**: the
 * published frame count, the clock that plays an animation, the play/pause request the
 * clock answers, and the strip at the top-left.
 *
 * Split out of [MediaViewerPlayer] when the clock arrived and pushed that file past the
 * size mandate — the same cut [MediaViewerPlayerOverlays] made before it, and for the
 * same reason: none of this has anything to do with laying the player out.
 *
 * **A photograph still composes the tree it always did.** Both effects return before
 * doing anything for a set with one frame or no timings, and [showStrip] is false, so
 * what a single picture adds here is two comparisons.
 */
@Composable
internal fun BoxScope.MediaViewerPlayerFrames(
    state: MediaViewerState,
    strip: FrameStripModel,
    activeItem: MediaItem?,
    thumbnails: ViewerThumbnails,
    showStrip: Boolean,
    bottomPadding: Dp,
    isFrozen: Boolean = false,
    /** An animation's clock (RD-501), published for the keys. */
    transport: FrameTransport? = null
) {
    // Only for a file that has more than one picture in it, so an ordinary
    // photograph composes byte for byte the tree it always did.
    LaunchedEffect(transport) { state.frameTransport = transport }
    LaunchedEffect(strip) {
        state.frameCount = strip.frames.size.coerceAtLeast(1)
        // The label's frame numbers last from one animation to the next and end with the first
        // file of another kind — a film, a track, or a read strip that does not play (RD-501).
        val otherKind = activeItem !is MediaItem.Image || (strip.frames.isNotEmpty() && !strip.isAnimated)
        if (otherKind) state.showFrameNumbers = false
    }
    FramePlaybackEffect(state, strip, isFrozen)
    StreamedFramesEffect(state, strip, activeItem, isFrozen)
    FramePauseRequestEffect(state, strip)

    if (activeItem == null || !showStrip) return
    // A PDF's thumbnails follow night reading (R111-132): the strip loads them again when it turns.
    val night = remember { AppDependencies.settingsRepository }.settings.collectAsState().value.pdfNightReading
    val documents = remember { DocumentDependencies() }

    key(night) {
        FrameStrip(
            item = activeItem,
            frames = strip.frames,
            // A PDF's row in view, all of it (R111-120); `frameIndex` is its first page there.
            selectedIndex = state.frameIndex,
            selectedCount = if (activeItem is MediaItem.Document) state.pagesAcross else 1,
            loadPreview = { item, frame ->
                val preview = thumbnails.preview(item, frame)
                if (night && item is MediaItem.Document && preview != null) nightPreview(documents.documents, item.file, frame, preview) else preview
            },
            onSelectFrame = {
                // Reaching for a frame by hand is asking the animation to stand
                // still; one that walked away from the frame just chosen would be
                // the only surprising thing here.
                state.isFramePlaying = false
                state.frameIndex = it
            },
            // Which frames carry an edit of their own (ME-157). A burst is a place where
            // an edit can hide: five thumbnails, one of them following a rule of its own,
            // and nothing on screen saying which.
            editedFrames = rememberEditedFrames(activeItem.file.absolutePath),
            // Top-left, 12 / 16 into the area under the bar — the editor's place too, so entering
            // it does not move the strip (RD-204). It stops short of the transport and carousel.
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 12.dp, top = 16.dp, bottom = bottomPadding)
        )
    }
}
