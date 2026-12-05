package com.woka.feature.viewer.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import com.woka.feature.editor.EditorSaveStatus
import com.woka.feature.viewer.audio.AudioSession
import com.woka.feature.viewer.video.engine.PlayerStart
import com.woka.feature.viewer.video.engine.VideoPlayerState
import kotlinx.coroutines.flow.first

/**
 * The viewer's film let go while the editor covers it, and built again on the way out
 * (R110-002). Below [VideoHandoff.releaseFromPx] nothing here acts: the player stays paused
 * under the editor as before (`EditorPauseEffect`).
 *
 * **In.** On the first composition with [covered] the snapshot is taken — before
 * `EditorPauseEffect`, composed after this, has paused anything, so `playing` is the film's
 * own state — and [VideoHandoff.released] drops the player from the composition, where the
 * ordinary `PipManager.releaseState` disposes it.
 *
 * **Out.** Not before the old decoder has finished — a quick return would open the file
 * beside a native release still running — and not before a `Done` has written: `saveAction`
 * closes the overlay first and saves after, and the place is read on the result the save
 * leaves, or on the old one if it failed. The start goes to the new player's resume point
 * (`PlayerStart`), so it is one seek.
 *
 * **Until the new player shows a frame of its own** the snapshot stays: the new player starts
 * on the frame left behind (see `rememberViewerVideoState`), and the stream's size stands in
 * for the zoom ([ViewerMedia.Video]'s native size) until the tracks are read.
 */
@Composable
internal fun VideoHandoffEffect(handoff: VideoHandoff, player: VideoPlayerState?, covered: Boolean) {
    LaunchedEffect(covered, player) {
        if (!covered || player == null || AudioSession.owns(player)) return@LaunchedEffect
        if (handoff.wants(player)) handoff.release(player)
    }
    LaunchedEffect(covered, handoff.released) {
        val snapshot = handoff.snapshot
        if (covered || !handoff.released || snapshot == null) return@LaunchedEffect
        snapshot.teardown.join()
        snapshotFlow { EditorSaveStatus.inFlight }.first { it == 0 }
        PlayerStart.put(snapshot.file.absolutePath) { snapshot.startIn(resultClockOf(it.file), it.durationMs) }
        handoff.released = false
    }
    LaunchedEffect(player) {
        val snapshot = handoff.snapshot ?: return@LaunchedEffect
        if (player == null) return@LaunchedEffect
        snapshotFlow { player.currentFrame }.first { it != null && it !== snapshot.poster }
        handoff.snapshot = null
    }
    // A viewer closed or moved on with a start nobody claimed leaves none behind.
    DisposableEffect(handoff) {
        onDispose { handoff.snapshot?.let { PlayerStart.drop(it.file.absolutePath) } }
    }
}

/**
 * A player built for a return: the frame left behind until its own lands, and playing only if
 * it played on the way in and the place is not past the end of what `Done` left.
 */
internal fun VideoPlayerState.seed(snapshot: VideoSnapshot) {
    currentFrame = snapshot.poster
    currentFrameHdrInfo = snapshot.posterHdr
    isPlaying = snapshot.playing && !snapshot.pastEnd(resultClockOf(file))
}
