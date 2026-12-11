package com.woka.feature.viewer.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntSize
import com.woka.core.data.MediaItem
import com.woka.core.data.StillColorInfo
import com.woka.feature.viewer.video.engine.VideoPlayerState
import com.woka.feature.viewer.video.engine.decode.isAudioOnly
import com.woka.feature.viewer.video.engine.probe.swapsSides

/**
 * What the viewer is showing.
 *
 * Before this, media in the viewer had no type: it was an `ImageBitmap` plus a
 * nullable `VideoPlayerState`, threaded together through the whole shell, and every
 * consumer answered "is this even a video?" again with `?.` and `if (… != null)`.
 * "An image in the viewer" did not exist as a concept — it was `videoState == null`.
 * That is the root of why the image and video viewers are inseparable.
 *
 * **The decoded frame is deliberately not a constructor value.** `currentFrame` is
 * rewritten by the presenter at the decoder's rate; carrying it here would mint a
 * new [ViewerMedia] every frame and push it down the entire tree. The frame stays a
 * `mutableStateOf` on [VideoPlayerState] and is read at the leaf that draws it.
 */
@Stable
sealed interface ViewerMedia {

    /** Drawn until a decoded frame exists, and what the file-change animation keys on. */
    val poster: ImageBitmap

    /** The media's own pixel dimensions — what the "Actual size" preset means. */
    val nativeSize: IntSize

    /**
     * [sourceSize] is the file's own dimensions, which are **not** the poster's
     * whenever the poster is a stand-in: the viewer draws a small preview while
     * the picture decodes, and may hold a large one capped below native. Every
     * zoom percentage and "Actual size" are defined against native 1:1 pixels,
     * so reading them off the poster made them wrong for as long as it was not
     * the full thing — and `ContentScale.Fit` means the *drawn* rectangle never
     * depended on the poster's pixel count anyway, only its aspect ratio.
     *
     * [IntSize.Zero] falls back to the poster, which is what every construction
     * site that does not know better wants.
     */
    @Immutable
    data class Still(
        override val poster: ImageBitmap,
        val sourceSize: IntSize = IntSize.Zero,
        /** How its pixels are encoded; SDR sRGB unless a decoder said otherwise. */
        val color: StillColorInfo = StillColorInfo.Sdr
    ) : ViewerMedia {
        override val nativeSize: IntSize
            get() = sourceSize.takeIf { it != IntSize.Zero }
                ?: IntSize(poster.width, poster.height)
    }

    @Stable
    class Video(
        val player: VideoPlayerState,
        override val poster: ImageBitmap,
        /** The stream's size known before the tracks are read: a player rebuilt after the editor (R110-002). */
        private val nativeHint: IntSize = IntSize.Zero
    ) : ViewerMedia {

        /** The frame to draw right now; falls back to the poster before the first decode. */
        val frame: ImageBitmap
            get() = player.currentFrame ?: poster

        /**
         * The *stream's* dimensions, not the decoded frame's: video may be decoded
         * smaller than native to fit the surface (§6), and the zoom presets — Actual
         * size above all — still mean native 1:1. Knowledge that used to sit in the
         * middle of `MediaViewerContent`.
         *
         * The fallback chain matters and is unchanged: a video's poster is a ≤400px
         * thumbnail, so reporting it as the native size would make "Actual" wrong
         * until the tracks are probed.
         */
        override val nativeSize: IntSize
            get() {
                val track = player.tracks.mediaTracks.video
                    .firstOrNull { it.index == player.tracks.selectedVideoIndex }
                return if (track?.width != null && track.height != null) {
                    // As shown: a phone's portrait clip is stored on its side (VF-105).
                    if (swapsSides(player.pictureFilter.turns)) IntSize(track.height, track.width)
                    else IntSize(track.width, track.height)
                } else {
                    nativeHint.takeIf { it != IntSize.Zero } ?: IntSize(frame.width, frame.height)
                }
            }
    }
}

/** Missing audio cover or rejected video: the stage draws its placeholder or failure notice. */
private val NO_COVER = ImageBitmap(1, 1)

/**
 * A track (AP-003): the player, and its cover when it has one. Not a picture — the
 * stage draws it, the zoom and size modes have nothing to act on.
 */
@Stable
class AudioMedia(val player: VideoPlayerState, val cover: ImageBitmap?) : ViewerMedia {
    override val poster: ImageBitmap = cover ?: NO_COVER
    override val nativeSize: IntSize get() = IntSize(poster.width, poster.height)
}

/**
 * A PDF's media before its poster, or with none: a protected file's never decodes (R111-102). The
 * document stage draws its own states, so it does not wait behind a spinner for page 1's preview.
 */
fun documentStandIn(item: MediaItem?): ViewerMedia? = if (item is MediaItem.Document) ViewerMedia.Still(NO_COVER) else null

/** The player, when there is one. For the branches that genuinely have to ask. */
val ViewerMedia.player: VideoPlayerState?
    get() = (this as? ViewerMedia.Video)?.player ?: (this as? AudioMedia)?.player

/**
 * Builds the media the shell shows. Null until the poster has decoded, except for an
 * explicit video failure: waiting for a rejected poster would hide its notice forever.
 */
@Composable
fun rememberViewerMedia(
    poster: ImageBitmap?,
    player: VideoPlayerState?,
    sourceSize: IntSize = IntSize.Zero,
    color: StillColorInfo = StillColorInfo.Sdr,
    nativeHint: IntSize = IntSize.Zero
): ViewerMedia? {
    val unsupported = player?.videoFailure?.message
    return remember(poster, player, sourceSize, color, unsupported, nativeHint) {
        when {
            // A track shows without a cover, so it does not wait for one.
            player?.isAudioOnly == true -> AudioMedia(player, poster)
            player != null && unsupported != null -> ViewerMedia.Video(player, NO_COVER)
            poster == null -> null
            player != null -> ViewerMedia.Video(player, poster, nativeHint)
            else -> ViewerMedia.Still(poster, nativeHint.takeIf { it != IntSize.Zero } ?: sourceSize, color)
        }
    }
}
