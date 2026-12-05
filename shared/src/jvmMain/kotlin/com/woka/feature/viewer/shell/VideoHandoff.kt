package com.woka.feature.viewer.shell

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.unit.IntSize
import com.woka.core.ui.image.AppliedVideoEdits
import com.woka.core.ui.image.EditedClock
import com.woka.feature.viewer.pip.PipManager
import com.woka.feature.viewer.video.engine.VideoPlayerState
import com.woka.feature.viewer.video.engine.probe.HdrInfo
import com.woka.feature.viewer.video.sourceOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import java.io.File

/**
 * A covered film is released from 1440p up (the author, 2026-12-05): what the viewer holds
 * follows the frame's pixels, ~0.45 GiB at 1080p and ~1.5 GiB at 4K HDR (R110-007), and a
 * smaller one comes back in no time where it is.
 */
internal const val RELEASE_VIDEO_PX = 3_600_000L

/** How near the result's end a restored film counts as finished rather than resumed. */
private const val END_MARGIN_MS = 250L

/** Teardowns outlive the viewer: a closed viewer must not leave a decoder half released. */
private val teardownScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

/**
 * What a player released under the editor leaves for its return (R110-002): the place on the
 * result's clock, whether it played, one frame to show until the new player has its own, and
 * the stream's size, so zoom and pan keep meaning the same pixels meanwhile.
 */
internal class VideoSnapshot(
    val file: File,
    val resultMs: Long,
    val playing: Boolean,
    val poster: ImageBitmap?,
    val posterHdr: HdrInfo?,
    val nativeSize: IntSize,
    /** The old player's decode jobs and frames, gone once it completes. */
    val teardown: Job
)

/**
 * One viewer file's release under the editor. [snapshot] is set from the release until the new
 * player has put up a frame of its own; [released] while there is no player at all.
 */
@Stable
internal class VideoHandoff(
    /** The frame area a film is released from; tests lower it to reach their small fixtures. */
    val releaseFromPx: Long = RELEASE_VIDEO_PX
) {
    var snapshot: VideoSnapshot? by mutableStateOf(null)
    var released by mutableStateOf(false)

    /** Whether [player] is one to release now: big enough, and the viewer's alone. */
    fun wants(player: VideoPlayerState): Boolean {
        if (PipManager.isPipActive && PipManager.videoState === player) return false
        val size = ViewerMedia.Video(player, player.currentFrame ?: return false).nativeSize
        return size.width.toLong() * size.height >= releaseFromPx
    }

    /** Takes the snapshot and lets [player] go; the caller drops it from the composition. */
    fun release(player: VideoPlayerState) {
        val poster = player.currentFrame ?: return
        val clock = resultClockOf(player.file)
        // Edit again before the restored player landed: its play head is not the place yet.
        val previous = snapshot
        snapshot = VideoSnapshot(
            file = player.file,
            resultMs = previous?.resultMs ?: clock?.toTimeline(player.currentPositionMs) ?: player.currentPositionMs,
            playing = previous?.playing ?: player.isPlaying,
            poster = poster,
            posterHdr = player.currentFrameHdrInfo,
            nativeSize = ViewerMedia.Video(player, poster).nativeSize,
            teardown = teardownScope.launch { player.finishRelease(poster) }
        )
        released = true
    }
}

/**
 * Waits out [VideoPlayerState.dispose] — which only cancels — and frees the frames nothing can
 * draw any more (`FrameRetention.releaseAll`). The disposal itself is the viewer's ordinary one,
 * `PipManager.releaseState`, run when the player leaves the composition.
 */
private suspend fun VideoPlayerState.finishRelease(poster: ImageBitmap?) {
    dispose()
    listOfNotNull(grabberJob, audioDecodeJob, presenterJob, audioJob).joinAll()
    frameRetention.releaseAll(poster?.asSkiaBitmap())
}

/** The film's edit as its slider reads it, or null when `Done` cut nothing. */
internal fun resultClockOf(file: File): EditedClock? =
    AppliedVideoEdits.editOf(file)?.clock?.takeIf { it.ranges.isNotEmpty() }

/**
 * Whether the place left is at or past the end of the result [clock] — today's, which a `Done`
 * may have shortened. An uncut film is as long as ever, so the place is always inside it.
 */
internal fun VideoSnapshot.pastEnd(clock: EditedClock?): Boolean =
    clock != null && resultMs >= clock.totalMs - END_MARGIN_MS

/** The source position to start at: the place left on the result [clock], clamped inside it. */
internal fun VideoSnapshot.startIn(clock: EditedClock?, durationMs: Long): Long {
    val total = clock?.totalMs ?: durationMs
    return clock.sourceOf(resultMs.coerceIn(0L, (total - 1L).coerceAtLeast(0L)))
}
