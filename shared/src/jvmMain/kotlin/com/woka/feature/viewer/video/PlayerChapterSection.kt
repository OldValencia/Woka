package com.woka.feature.viewer.video

import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.woka.feature.viewer.video.engine.VideoPlayerState
import com.woka.feature.viewer.shell.PopoverListRow

/**
 * Chapter list of the Settings ⚙ popover's Chapters page (§4, a page since R110-003,
 * which titles it — so no label here). Each row ends in its start time, with hours
 * when the file runs that long, the same rule as the time label. Secondary navigation
 * belongs in the settings drawer, same reasoning as Video Track (§2.3).
 *
 * **On the result** (R110-004): a film `Done` cut lists its edited chapters, and a row
 * seeks through the result clock — ME-285 hid the page on a cut film, whose rows seeked in
 * the source time the cut had moved.
 */
@Composable
internal fun PlayerChapterSection(videoState: VideoPlayerState) {
    val chapters = rememberShownChapters(videoState)
    if (chapters.isEmpty()) return
    val clock = rememberResultClock(videoState)

    // currentPositionMs changes at the presenter's rate; derived so the rows only
    // recompose when the play head actually crosses a boundary.
    val currentIndex by remember(chapters, clock) {
        derivedStateOf {
            val position = clock?.toTimeline(videoState.currentPositionMs) ?: videoState.currentPositionMs
            chapters.indexOfFirst { position >= it.startMs && position < it.endMs }
        }
    }

    val withHours = usesHours(clock?.totalMs ?: videoState.durationMs)
    chapters.forEachIndexed { index, chapter ->
        PopoverListRow(
            label = chapter.title,
            selected = index == currentIndex,
            onClick = { seekOnResult(videoState, clock, chapter.startMs) },
            trailing = formatTime(chapter.startMs, withHours)
        )
    }
}
