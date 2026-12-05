package com.woka.feature.viewer.video

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.woka.core.ui.image.AppliedVideoEdits
import com.woka.feature.viewer.shell.slider.SliderSegment
import com.woka.feature.viewer.shell.slider.WHOLE_TRACK
import com.woka.feature.viewer.video.engine.VideoPlayerState
import com.woka.feature.viewer.video.model.MediaChapter

/**
 * Chapters as track segments (§4). The only place that knows a chapter is a time
 * range: the shared slider is handed plain fractions, which is what stopped it
 * from having to import the video package to draw its own track.
 */
internal fun chapterSegments(
    chapters: List<MediaChapter>,
    durationMs: Long
): List<SliderSegment> {
    if (chapters.isEmpty() || durationMs <= 0L) return WHOLE_TRACK
    return chapters.map { chapter ->
        SliderSegment(
            start = chapter.startMs.toFloat() / durationMs,
            end = chapter.endMs.toFloat() / durationMs,
            label = chapter.title
        )
    }
}

/**
 * The chapters the viewer shows, on the **result** (R110-004): the edit's list where it states
 * one, else the file's own table. A film `Done` cut always states one, so the table is read
 * only where source time and the result's are the same. Re-read when a save moves
 * `AppliedVideoEdits.generation`, as the clock is.
 */
@Composable
internal fun rememberShownChapters(player: VideoPlayerState?): List<MediaChapter> {
    val file = player?.file
    val edited = remember(file, AppliedVideoEdits.generation) {
        file?.let { AppliedVideoEdits.editOf(it) }?.chapters?.map { MediaChapter(it.startMs, it.endMs, it.title.ifEmpty { UNTITLED }) }
    }
    return edited ?: player?.tracks?.chapters.orEmpty()
}

/** The slider's chapter segments over [shownMs], the length it shows (ME-285). */
@Composable
internal fun rememberChapterSegments(player: VideoPlayerState?, shownMs: Long): List<SliderSegment> {
    val chapters = rememberShownChapters(player)
    return remember(chapters, shownMs) { chapterSegments(chapters, shownMs) }
}

/** An edited chapter with no title (R110-004), as the editor writes it. */
private const val UNTITLED = "Untitled"
