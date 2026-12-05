package com.woka.feature.editor.tools.trim

/**
 * What the strip's clip edits do to the chapter marks (R110-004), and how the file's own
 * chapters are laid on a cut. Split from `ChapterMarks.kt` at the size mandate.
 *
 * **A clip edit and its marks are one step**: the strip writes both through one
 * `TrimTool.opFor`, so an undo never leaves a mark on a clip that no longer exists. Trimming,
 * moving a clip and changing its speed change nothing here — the marks are on the content,
 * and `landed` places them on whatever the clip now is.
 */

/** A split of clip [leftId]: the marks at or after [right]'s start go to the right-hand part. */
fun List<ChapterMark>.afterSplit(leftId: String, right: TrimClip): List<ChapterMark> =
    map { if (it.clipId == leftId && it.sourceMs >= right.fromMs) it.copy(clipId = right.id) else it }

/** A join: the marks of clip [goneId], which no longer exists, go to clip [intoId] that took it in. */
fun List<ChapterMark>.afterJoin(goneId: String, intoId: String): List<ChapterMark> =
    map { if (it.clipId == goneId) it.copy(clipId = intoId) else it }

/** A duplicate: copy [copyId] carries copies of clip [fromId]'s marks, each under a fresh id. */
fun List<ChapterMark>.afterDuplicate(fromId: String, copyId: String, newId: () -> String): List<ChapterMark> =
    this + filter { it.clipId == fromId }.map { it.copy(id = newId(), clipId = copyId) }

/** A deleted clip's marks go with it; the undo that restores the clip restores them. */
fun List<ChapterMark>.afterDeleteClip(clipId: String): List<ChapterMark> = filterNot { it.clipId == clipId }

/**
 * `Undo all cuts`: every mark back on the whole film. Copies of one mark left by duplicates
 * collapse into the first, which is the original — a copy is always added after it.
 */
fun List<ChapterMark>.ontoWhole(): List<ChapterMark> =
    distinctBy { it.sourceMs }.map { it.copy(clipId = WHOLE_SOURCE_ID) }

/**
 * The file's own chapters — every one on the whole-file clip, as `probeChapterMarks` reads
 * them — laid on [clips]: each on the first clip in result order that holds its start, so a
 * duplicated range gives the mark to its first copy only. A start in a range that was cut
 * away goes to the clip that resumes the source after it, where it lands on that clip's
 * start edge; a start past every clip stays on the one that ends last, hidden.
 *
 * "The next clip" is taken in **source** order, not result order: after a reorder the first
 * clip in result order that ends past the start may begin long after it, and the mark would
 * land on the wrong edge.
 */
fun List<ChapterMark>.placedOn(clips: List<TrimClip>): List<ChapterMark> {
    val ranges = clips.filterNot { it.isFreeze }
    if (ranges.isEmpty()) return this
    return map { mark ->
        val home = ranges.firstOrNull { mark.sourceMs in it.fromMs until it.toMs }
            ?: ranges.filter { it.fromMs > mark.sourceMs }.minByOrNull { it.fromMs }
            ?: ranges.maxBy { it.toMs }
        mark.copy(clipId = home.id)
    }
}

/**
 * The chapters a document stands for: its own list, or — when it says nothing — the file's
 * embedded ones laid on its clips.
 */
fun chaptersOf(stored: List<ChapterMark>?, embedded: List<ChapterMark>, clips: List<TrimClip>): List<ChapterMark> =
    stored ?: embedded.placedOn(clips)

/**
 * What a commit writes for [marks] on [clips]: null — "the file's own chapters stand" — when
 * reading the file's chapters onto these clips would give exactly [marks] back, so a sitting
 * that only cut, or edited and edited back, writes no chapter list (R110-004, `Done`).
 */
fun List<ChapterMark>.toStore(embedded: List<ChapterMark>, clips: List<TrimClip>): List<ChapterMark>? =
    takeUnless { it == embedded.placedOn(clips) }
