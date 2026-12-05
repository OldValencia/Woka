package com.woka.feature.editor.tools.trim

import androidx.compose.runtime.Immutable
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Chapters on the result, and the edits the lane makes, as pure functions over the marks and
 * the clip list (R110-004) — `ClipTimeline`'s shape, for the same reason: every rule about
 * where a chapter lands lives here, has no player in it and is unit-tested on its own
 * (`ChapterMarksTest`). The lane, the viewer and the render all read [onResult].
 *
 * **A frame is [frameMs], one source frame period.** No chapter starts on the film's last
 * frame, and a dragged start stops a frame short of its neighbours, so no chapter is ever
 * shorter than a picture.
 */

/** A mark where it lands on the result, at timeline millisecond [atMs]. */
@Immutable
data class LandedMark(val atMs: Long, val mark: ChapterMark)

/** One frame at [fps], in whole milliseconds; 30 fps where the file does not say. */
fun chapterFrameMs(fps: Double?): Long =
    (1000.0 / (fps?.takeIf { it > 0.0 } ?: FALLBACK_FPS)).roundToLong().coerceAtLeast(1L)

private const val FALLBACK_FPS = 30.0

/**
 * The marks that show, in result order. A mark outside its clip's kept range is hidden, not
 * dropped; one trimmed off the front lands on the clip's start edge, and where several land on
 * one edge only the latest shows — the earlier chapters' content is gone. A mark on the last
 * frame is hidden like a trimmed-off one.
 */
fun List<ChapterMark>.landed(clips: List<TrimClip>, frameMs: Long): List<LandedMark> {
    val landed = ArrayList<LandedMark>()
    var start = 0L
    for (clip in clips) {
        val own = filter { it.clipId == clip.id && (clip.isFreeze || it.sourceMs < clip.toMs) }
            .sortedWith(compareBy({ it.sourceMs }, { it.id }))
        for (mark in own) {
            // A freeze shows one frame for its whole hold, so every mark in it lands on its start.
            val into = if (clip.isFreeze) 0L else ((mark.sourceMs - clip.fromMs).coerceAtLeast(0L) / clip.speed.toDouble()).toLong()
            val at = start + into
            if (landed.lastOrNull()?.atMs == at) landed[landed.lastIndex] = LandedMark(at, mark)
            else landed += LandedMark(at, mark)
        }
        start += clip.lengthMs
    }
    return landed.filter { it.atMs < start - frameMs }
}

/**
 * The chapters as the viewer lists them and the render writes them: each runs to the next
 * start or to the end. Before the first mark is a lead with no title, so the list covers the
 * whole film; with no mark at all the film has no chapters.
 */
fun List<ChapterMark>.onResult(clips: List<TrimClip>, frameMs: Long): List<ChapterRange> {
    val landed = landed(clips, frameMs)
    if (landed.isEmpty()) return emptyList()
    val total = clips.totalMs()
    val lead = landed.first().atMs.takeIf { it > 0L }?.let { ChapterRange(0L, it, "", null) }
    return listOfNotNull(lead) + landed.mapIndexed { index, mark ->
        ChapterRange(mark.atMs, landed.getOrNull(index + 1)?.atMs ?: total, mark.mark.title, mark.mark.id)
    }
}

/**
 * Whether a chapter may start at [timelineMs]: not on the last frame, and not within a frame
 * of another chapter's start — [except]'s own, for a mark being moved, aside.
 */
fun List<ChapterMark>.isFreeAt(clips: List<TrimClip>, timelineMs: Long, frameMs: Long, except: String? = null): Boolean =
    timelineMs < clips.totalMs() - frameMs &&
        landed(clips, frameMs).none { it.mark.id != except && abs(it.atMs - timelineMs) < frameMs }

/** A new untitled mark [id] at [timelineMs], on the clip that plays there. */
fun List<ChapterMark>.addAt(clips: List<TrimClip>, timelineMs: Long, id: String): List<ChapterMark> {
    val at = clips.atTimeline(timelineMs) ?: return this
    return this + ChapterMark(id, clips[at.index].id, at.sourceMs)
}

/** Mark [id] moved to [timelineMs], onto whichever clip plays there. */
fun List<ChapterMark>.moveTo(clips: List<TrimClip>, id: String, timelineMs: Long): List<ChapterMark> {
    val at = clips.atTimeline(timelineMs) ?: return this
    return map { if (it.id == id) it.copy(clipId = clips[at.index].id, sourceMs = at.sourceMs) else it }
}

/** Mark [id] titled [title], trimmed; an empty title is kept as empty. */
fun List<ChapterMark>.renamed(id: String, title: String): List<ChapterMark> =
    map { if (it.id == id) it.copy(title = title.trim()) else it }

/**
 * Chapter [id] merged with its neighbour. **The earlier chapter stays**: its start and title
 * are kept and the later start goes. Unchanged for the first chapter merged backwards and the
 * last merged forwards.
 */
fun List<ChapterMark>.merge(clips: List<TrimClip>, frameMs: Long, id: String, withNext: Boolean): List<ChapterMark> {
    val landed = landed(clips, frameMs)
    val index = landed.indexOfFirst { it.mark.id == id }.takeIf { it >= 0 } ?: return this
    val gone = if (withNext) landed.getOrNull(index + 1) else landed[index].takeIf { index > 0 }
    return gone?.let { later -> filterNot { it.id == later.mark.id } } ?: this
}

/**
 * Chapter [id] removed — the same as merging it with the previous one, which now runs on.
 * The first chapter's stretch goes back to the untitled lead.
 */
fun List<ChapterMark>.deleteChapter(id: String): List<ChapterMark> = filterNot { it.id == id }
