package com.woka.feature.viewer.shell.frames

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import com.woka.core.data.HdrView
import com.woka.core.data.MediaItem
import com.woka.core.ui.image.AppliedStillEdits
import com.woka.feature.viewer.image.GifFrameStream
import com.woka.feature.viewer.image.displayColourOf
import com.woka.feature.viewer.image.displayable
import com.woka.feature.viewer.shell.MediaViewerState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext

/**
 * An animated GIF's pictures, from one forward decode (R110-005).
 *
 * [FramePlaybackEffect] owns the clock, the transport and the keys move `frameIndex`; this
 * follows the number, playing or paused, so a seek over a long GIF costs the frames between and
 * not a whole-file read per position. While it runs, `MediaViewerState.framesStreaming` tells
 * `StillLoadEffect` to leave the picture alone: its preview-then-full decode per frame is what
 * left a long GIF stuck on a blurred preview. A frame index that moved on while one decoded is
 * caught up to directly — the frames between are decoded but never drawn.
 *
 * **Per-file answers are read once.** The file's display colour was read for every frame, a
 * stream probe of the whole GIF: 70 ms a frame on a 400 MB one, which played at 5–10 fps
 * (author, 2026-12-01). It is read again only when the HDR mode changes.
 *
 * WebP keeps the old path: ffmpeg does not decode animated WebP. `Original` does too, since it
 * compares the frame as shot, which the stream does not produce.
 */
@Composable
internal fun StreamedFramesEffect(state: MediaViewerState, strip: FrameStripModel, item: MediaItem?, isFrozen: Boolean) {
    val file = (item as? MediaItem.Image)?.file
    LaunchedEffect(file, strip.frames, isFrozen, state.original.active) {
        val streamable = file != null && file.extension.equals("gif", ignoreCase = true)
        if (!streamable || isFrozen || !strip.isAnimated || state.original.active) return@LaunchedEffect
        val gif = checkNotNull(file)
        state.framesStreaming = true
        try {
            withContext(Dispatchers.IO) {
                var mode = HdrView.mode
                var colour = displayColourOf(gif)
                GifFrameStream(gif).use { stream ->
                    snapshotFlow { state.frameIndex }.conflate().collect { index ->
                        if (HdrView.mode != mode) {
                            mode = HdrView.mode
                            colour = displayColourOf(gif)
                        }
                        val decoded = stream.frameAt(index)
                        if (decoded == null) {
                            // Past what the file holds: the clock must not wait for it forever.
                            withContext(Dispatchers.Main) { state.streamedFrame = index }
                            return@collect
                        }
                        val shown = AppliedStillEdits.apply(gif, index, displayable(decoded, colour))
                        withContext(Dispatchers.Main) {
                            state.imageBitmap = shown
                            state.streamedFrame = index
                        }
                    }
                }
            }
        } finally {
            state.streamedFrame = -1
            state.framesStreaming = false
        }
    }
}
