package com.woka.feature.viewer.shell.frames

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import com.woka.core.data.frameDelayMs
import com.woka.core.data.playFrames
import com.woka.core.ui.components.frames.repeatCountFor
import com.woka.feature.viewer.shell.MediaViewerState
import kotlinx.coroutines.flow.first

/**
 * The clock an animated GIF or WebP has never had (animated-stills), wired to the
 * viewer's own frame number.
 *
 * **It moves one number.** `MediaViewerState.frameIndex` already says which frame is on
 * screen and the decode effect is already keyed on it, so playing an animation is
 * advancing that index on the frame's own timing — no second decode path, no player, and
 * the frame strip keeps working exactly as it did because it reads the same number.
 * The arithmetic of durations and repeats is `playFrames`, which the editor's canvas
 * runs too. The file's own repeat count is not read: Loop decides (RD-501), and it is a
 * key, so switching it mid-pass restarts the loop with the new count from where it stands.
 *
 * **Nothing runs for a still.** A photograph, a HEIC burst and a multi-page TIFF have no
 * durations ([FrameStripModel.isAnimated] is false), and this returns before its first
 * delay — the common case pays a comparison.
 *
 * [isFrozen] is "something is drawn over this viewer": the editor mounts above it and
 * leaves it composed, so without this the clock would keep decoding frames nobody can
 * see for as long as the editing lasts — and would hand back a different frame from the
 * one Cancel was supposed to return to.
 *
 * The first pass is as slow as the decoder: each frame is decoded when it is due, and skia
 * has to walk earlier frames to build a later one. From the second pass on every frame is
 * an `ImageBitmapCache` hit, so a loop settles into its declared speed.
 */
@Composable
internal fun FramePlaybackEffect(
    state: MediaViewerState,
    strip: FrameStripModel,
    isFrozen: Boolean = false
) {
    val timing by rememberUpdatedState(strip.framesFor(state.original.active))
    LaunchedEffect(state.activeItemPath, strip.frames, state.isFramePlaying, state.isFrameLooping, isFrozen) {
        if (isFrozen || !strip.isAnimated || !state.isFramePlaying) return@LaunchedEffect
        playFrames(
            frames = strip.frames,
            repeatCount = repeatCountFor(state.isFrameLooping),
            frameAt = { state.frameIndex },
            show = { state.frameIndex = it },
            onFinished = { state.isFramePlaying = false },
            frameDelay = { frame ->
                val timed = timing.getOrNull(frame.index)?.takeIf { it.index == frame.index }
                (timed ?: frame).frameDelayMs()
            },
            speed = { state.frameSpeed },
            // A streamed GIF's clock waits for its picture: after a seek back the stream decodes
            // from the first frame, and the time ran on while the picture stood (R110-005).
            ready = {
                snapshotFlow { !state.framesStreaming || state.streamedFrame == state.frameIndex }.first { it }
            }
        )
    }
}

/**
 * "Play/pause was asked for" — by a click on the picture or by Space, which raise the
 * same event (`MediaViewerState.playPauseEvent`).
 *
 * Keyed on the counter rather than on a boolean, because two taps in a row have to be
 * two toggles; `ViewerEvent` exists for exactly that and its own doc says why a
 * timestamp did not work. Seq 0 is "never raised" and must not toggle anything on the
 * first composition.
 */
@Composable
internal fun FramePauseRequestEffect(state: MediaViewerState, strip: FrameStripModel) {
    val seq = state.playPauseEvent.seq
    LaunchedEffect(seq) {
        if (seq == 0 || !strip.isAnimated) return@LaunchedEffect
        state.isFramePlaying = !state.isFramePlaying
    }
}
