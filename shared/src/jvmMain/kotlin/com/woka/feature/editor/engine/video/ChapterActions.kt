package com.woka.feature.editor.engine.video

import com.woka.feature.editor.EditorUndoToast
import com.woka.feature.editor.core.NO_CLIP
import com.woka.feature.editor.tools.trim.ChapterMark
import com.woka.feature.editor.tools.trim.TrimTool
import com.woka.feature.editor.tools.trim.addAt
import com.woka.feature.editor.tools.trim.deleteChapter
import com.woka.feature.editor.tools.trim.isFreeAt
import com.woka.feature.editor.tools.trim.landed
import com.woka.feature.editor.tools.trim.merge
import com.woka.feature.editor.tools.trim.moveTo
import com.woka.feature.editor.tools.trim.onResult
import com.woka.feature.editor.tools.trim.renamed
import com.woka.feature.editor.tools.trim.totalMs

/**
 * What the chapter lane, its menu and the Clips tab do to the chapters (R110-004), each one step
 * through `StripState.apply` — `StripActions`' shape for the marks. Selecting a chapter is a step
 * of its own, as selecting a clip is (ME-221; the author, 2026-12-04): it takes the clip's slot,
 * so the two are never selected together, and an add, a merge or a delete selects inside its step.
 */

/** Selects chapter [id] as its own step and opens Clips, where its title is. */
internal fun StripState.selectChapter(id: String, focusTitle: Boolean = false) {
    edits.pick(id, NO_CLIP)
    edits.openTool(TrimTool.manifest.id)
    if (focusTitle) lane.focusTitle = id
}

/**
 * Opens the sitting on the chapter holding [resultMs] (R110-004, the viewer's Edit chapters), in
 * Clips, as the state it started in — no step. Before the first chapter nothing is selected.
 */
internal fun StripState.openOnChapterAt(resultMs: Long) {
    val id = chapters.onResult(clips, frameMs).lastOrNull { resultMs >= it.startMs }?.markId ?: return
    edits.openOn(id)
    edits.openTool(TrimTool.manifest.id)
}

/** The play head, on the result. */
internal val StripState.playHeadMs: Long get() = walk.timelineMs(clips, player.currentPositionMs)

/** Why no chapter can start at [timelineMs], or null when one can — [except]'s own start aside. */
internal fun StripState.whyNoChapterAt(timelineMs: Long, except: String? = null): String? = when {
    chapters.isFreeAt(clips, timelineMs, frameMs, except) -> null
    timelineMs >= clips.totalMs() - frameMs -> "A chapter cannot start on the last frame."
    else -> "A chapter already starts here."
}

/**
 * A new untitled chapter at [timelineMs] — the placeholder's 00:00, or the play head — selected,
 * with its title field focused. Says why instead where no chapter can start.
 */
internal fun StripState.addChapterAt(timelineMs: Long) {
    whyNoChapterAt(timelineMs)?.let { return EditorUndoToast.say(it) }
    val id = newChapterId()
    edits.pick(id, NO_CLIP, step = false)
    edits.openTool(TrimTool.manifest.id)
    apply(clips, chapters.addAt(clips, timelineMs, id))
    lane.focusTitle = id
}

/**
 * Chapter [id] started at [timelineMs], typed in its `Starts at` field: past its neighbours if
 * asked, as `Move start…` places it. Says why instead where no chapter can start; true if moved.
 */
internal fun StripState.moveChapterTo(id: String, timelineMs: Long): Boolean {
    whyNoChapterAt(timelineMs, except = id)?.let { EditorUndoToast.say(it); return false }
    apply(clips, chapters.moveTo(clips, id, timelineMs))
    return true
}

/** Chapter [id] titled [title]: nothing happens for the title it already has. */
internal fun StripState.renameChapter(id: String, title: String) = apply(clips, chapters.renamed(id, title))

/** Merges chapter [id] with its neighbour; the earlier one stays, and is selected. */
internal fun StripState.mergeChapter(id: String, withNext: Boolean) {
    val before = chapters
    val after = before.merge(clips, frameMs, id, withNext)
    if (after == before) return
    val landed = before.landed(clips, frameMs)
    val kept = if (withNext) id else landed.getOrNull(landed.indexOfFirst { it.mark.id == id } - 1)?.mark?.id
    edits.pick(kept, NO_CLIP, step = false)
    apply(clips, after)
}

/** Removes chapter [id]; the one before it runs on. The Undo toast offers it back (RD-401). */
internal fun StripState.removeChapter(id: String) {
    if (chapters.none { it.id == id }) return
    edits.pick(null, NO_CLIP, step = false)
    apply(clips, chapters.deleteChapter(id))
    EditorUndoToast.offer("Chapter removed. The one before it now runs on.", edits::undo)
}

/** The visible chapter [id] stands for, or null for a mark this cut hides. */
internal fun StripState.landedChapter(id: String?): ChapterMark? =
    id?.let { wanted -> chapters.landed(clips, frameMs).firstOrNull { it.mark.id == wanted }?.mark }
