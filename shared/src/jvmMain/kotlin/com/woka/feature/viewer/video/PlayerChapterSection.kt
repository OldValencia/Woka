package com.woka.feature.viewer.video

import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.woka.feature.viewer.video.engine.VideoPlayerState
import com.woka.feature.viewer.video.engine.seek
import com.woka.feature.viewer.shell.PopoverListRow

/**
 * Chapter list of the Settings ⚙ popover's Chapters page (§4, a page since R110-003,
 * which titles it — so no label here). Each row ends in its start time, with hours
 * when the file runs that long, the same rule as the time label. Secondary navigation
 * belongs in the settings drawer, same reasoning as Video Track (§2.3).
 *
 * **Hidden on a film `Done` cut, too** (ME-285, the author 2026-11-05): its rows seek in
 * source time, which a cut has moved. The slider keeps them, laid on the result
 * (`chapterSegmentsOnResult`); editing chapters is planned for 1.0.9.
 */
@Composable
internal fun PlayerChapterSection(videoState: VideoPlayerState) {
    val chapters = videoState.tracks.chapters
    if (chapters.isEmpty() || rememberResultClock(videoState) != null) return

    // currentPositionMs changes at the presenter's rate; derived so the rows only
    // recompose when the play head actually crosses a boundary.
    val currentIndex by remember(chapters) {
        derivedStateOf {
            val position = videoState.currentPositionMs
            chapters.indexOfFirst { position >= it.startMs && position < it.endMs }
        }
    }

    val withHours = usesHours(videoState.durationMs)
    chapters.forEachIndexed { index, chapter ->
        PopoverListRow(
            label = chapter.title,
            selected = index == currentIndex,
            onClick = { videoState.seek(chapter.startMs) },
            trailing = formatTime(chapter.startMs, withHours)
        )
    }
}
