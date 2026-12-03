package com.woka.feature.viewer.video

import androidx.compose.runtime.Composable
import com.woka.core.data.WokaSettings
import com.woka.feature.viewer.shell.PopoverListRow
import com.woka.feature.viewer.shell.PopoverSectionLabel
import com.woka.feature.viewer.video.engine.VideoPlayerState
import com.woka.feature.viewer.video.engine.track.resetTracksForThisFile
import com.woka.feature.viewer.video.engine.track.selectVideoTrack

/**
 * The Settings ⚙ popover's Tracks page (R110-003): the video stream picker and the
 * way back from a file's own track choices. Audio and subtitle tracks are chosen in
 * their own drop-ups; this page holds what has no toolbar button of its own.
 */
@Composable
internal fun PlayerTracksPage(videoState: VideoPlayerState, settings: WokaSettings) {
    val videoTracks = videoState.tracks.mediaTracks.video
    // A single video stream is the overwhelmingly common case; a one-entry track list
    // there would be noise, so it stays hidden (§2.3).
    if (videoTracks.size > 1) {
        PopoverSectionLabel("Video Track")
        videoTracks.forEach { track ->
            PopoverListRow(
                label = track.label,
                selected = track.index == videoState.tracks.selectedVideoIndex,
                onClick = { videoState.selectVideoTrack(track.index) }
            )
        }
    }
    // The per-file record wins over the folder layer, so a file configured once keeps
    // its choice forever. This is the way back (Step 15) — here rather than in the
    // subtitle popover, which is a list of tracks, not a place for a destructive action.
    PopoverResetRow(
        label = "Reset tracks for this file",
        enabled = settings.trackPrefsPerFile.containsKey(videoState.file.absolutePath),
        onReset = { videoState.resetTracksForThisFile() },
        disabledHint = "Nothing to reset: no track was chosen in this file, " +
            "so it already opens on the folder or container default"
    )
}
