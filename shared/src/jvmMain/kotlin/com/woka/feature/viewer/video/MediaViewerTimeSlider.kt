package com.woka.feature.viewer.video

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.woka.core.ui.icons.Icons
import com.woka.feature.viewer.shell.slider.MediaSlider
import com.woka.feature.viewer.shell.slider.SliderPreview
import com.woka.feature.viewer.shell.slider.defaultMediaSliderStyle
import com.woka.feature.viewer.video.engine.VideoPlayerState
import com.woka.feature.viewer.video.engine.pauseForSeek
import com.woka.feature.viewer.video.engine.preview.rememberSeekPreview
import com.woka.feature.viewer.video.engine.resumeAfterSeek
import com.woka.feature.viewer.video.engine.seek
import com.woka.feature.viewer.video.engine.skipBy

/**
 * [position] stays a lambda through this whole function: invoking it here would
 * put the play-head read in this scope and recompose the skip buttons and their
 * `painterResource` lookups on every presented frame (§10.5). It is called only
 * inside [TimeLabel] and inside [MediaSlider], the two places that move.
 */
@Composable
fun MediaViewerTimeSlider(
    videoState: VideoPlayerState?,
    position: () -> Long,
    durationMs: Long,
    modifier: Modifier = Modifier,
    // True while the pointer is on the bar, hovering or dragging. The chrome uses it
    // to stay put: a pointer parked on the seek bar is the UI being read, not idle.
    onHoverChange: (Boolean) -> Unit = {},
    // False in PiP's compact bar (RD-601): the arrow keys still skip.
    showSkip: Boolean = true
) {
    // The result's time when `Done` cut the film (ME-285) — see `ResultClock`.
    val sourceMs = durationMs
    val clock = rememberResultClock(videoState)
    val shownMs = clock?.totalMs ?: sourceMs
    val shown = { clock?.toTimeline(position()) ?: position() }
    val seekShown = { ms: Long -> seekOnResult(videoState, clock, ms) }

    // Null unless there is a video with a known duration. Owns two grabbers and one
    // low-priority thread; see the package for why previews can never outrank the
    // picture.
    val preview = rememberSeekPreview(videoState, sourceMs)
    val previewAspect = videoState?.previewAspect()
    // Tone-mapped when the stream is HDR, exactly as the played frame is.
    val previewPainter = rememberPreviewPainter(videoState, preview?.shown)
    // One shape for both labels and the tooltip, taken from the file rather than
    // from each value — see `MediaViewerTimeLabel`.
    val withHours = usesHours(shownMs)

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TransportTokens.gap, Alignment.CenterHorizontally)
    ) {
        // Deliberately the player's own position, not the drag target: while
        // scrubbing the label holds and the tooltip shows where the release lands.
        TimeLabel(withHours = withHours, position = shown, modifier = Modifier.widthIn(min = TransportTokens.timeMinWidth))

        if (showSkip && shownMs >= 6000L) {
            SkipButton(
                icon = Icons.Static.SkipBackward5,
                contentDescription = "Skip back 5s",
                shortcut = "←",
                enabled = videoState != null,
                onClick = { videoState?.skipBy(-5000) },
                modifier = Modifier.testTag("viewer-skip-back")
            )
        }

        var isDragging by remember { mutableStateOf(false) }
        var sliderValue by remember { mutableStateOf(0f) }

        MediaSlider(
            value = {
                if (isDragging) {
                    sliderValue
                } else if (shownMs > 0) {
                    (shown().toFloat() / shownMs.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
            },
            onValueChange = {
                if (!isDragging) {
                    isDragging = true
                    videoState?.pauseForSeek()
                }
                sliderValue = it
            },
            onValueChangeFinished = {
                if (isDragging) {
                    seekShown((sliderValue * shownMs).toLong())
                    videoState?.resumeAfterSeek()
                    isDragging = false
                }
            },
            tooltipText = { formatTime((it * shownMs).toLong(), withHours) },
            // The aspect is supplied only once something has been shown, so a file
            // that never produces a still keeps a plain pill rather than a permanent
            // empty hole — that field is what turns the pill into a frame window.
            tooltipPreview = SliderPreview(
                painter = previewPainter,
                aspect = previewAspect?.takeIf { preview?.hasShown == true }
            ),
            onTooltipPositionChange = { fraction ->
                onHoverChange(fraction != null)
                preview?.request(fraction?.let { clock.sourceOf((it * shownMs).toLong()) })
            },
            segments = videoState?.tracks?.chapters.orEmpty().let { chapters ->
                if (clock == null) chapterSegments(chapters, sourceMs) else chapterSegmentsOnResult(chapters, clock.ranges)
            },
            style = defaultMediaSliderStyle(),
            modifier = Modifier.weight(1f).testTag("viewer-seek")
        )

        if (showSkip && shownMs >= 6000L) {
            SkipButton(
                icon = Icons.Static.SkipForward5,
                contentDescription = "Skip forward 5s",
                shortcut = "→",
                enabled = videoState != null,
                onClick = { videoState?.skipBy(5000) },
                modifier = Modifier.testTag("viewer-skip-forward")
            )
        }

        TrailingTimeLabel(withHours = withHours, durationMs = shownMs, position = shown)
    }
}

/**
 * The media's own aspect, so a 2.39:1 film is not letterboxed inside a 16:9 hole.
 * Null until the tracks are probed, which is also what keeps the pill text-only
 * before there is anything to show.
 */
private fun VideoPlayerState.previewAspect(): Float? {
    val track = tracks.mediaTracks.video.firstOrNull { it.index == tracks.selectedVideoIndex }
    val width = track?.width ?: return null
    val height = track.height ?: return null
    return if (width > 0 && height > 0) width.toFloat() / height else null
}
