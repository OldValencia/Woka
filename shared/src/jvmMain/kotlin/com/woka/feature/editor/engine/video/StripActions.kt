package com.woka.feature.editor.engine.video

import com.woka.feature.editor.EditorUndoToast
import com.woka.feature.editor.core.NO_CLIP
import com.woka.feature.editor.tools.trim.TrimClip
import com.woka.feature.editor.tools.trim.afterDeleteClip
import com.woka.feature.editor.tools.trim.afterDuplicate
import com.woka.feature.editor.tools.trim.afterJoin
import com.woka.feature.editor.tools.trim.afterSplit
import com.woka.feature.editor.tools.trim.atTimeline
import com.woka.feature.editor.tools.trim.delete
import com.woka.feature.editor.tools.trim.duplicate
import com.woka.feature.editor.tools.trim.freezeAt
import com.woka.feature.editor.tools.trim.join
import com.woka.feature.editor.tools.trim.ontoWhole
import com.woka.feature.editor.tools.trim.split
import com.woka.feature.editor.tools.trim.wholeSource
import java.util.UUID

/**
 * The strip's three buttons — ✂ on the play head, and the selected clip's ⌫ and ⧉
 * (ME-212, ME-213).
 *
 * **On the strip, not in the inspector**, against the mockup's inspector row: a split
 * needs the play head and a delete needs the selection, and both live here, in the band.
 * An `ActionParam` would have to reach them through `EditorTool.resolve`, which is handed a
 * frame size and a histogram and — rightly — nothing that moves at sixty frames a second.
 * The mockup already calls the floating bar the shortcut; here it is the whole of it.
 *
 * Each is one history entry, through `StripState.apply`, and does nothing — pushes
 * nothing — when the list would not change: a split on a join, a delete of the last clip.
 */

/** Splits the clip under the play head at the play head's millisecond. */
internal fun StripState.splitAtPlayHead() {
    val at = walk.timelineMs(clips, player.currentPositionMs)
    val before = clips
    val after = before.split(at, newClipId())
    if (after == before) return
    // The new half keeps the look of the clip it was cut from (ME-215) — copied **before** the
    // cut is committed, so the step the cut makes holds it (ME-221).
    val cut = before.getOrNull(before.atTimelineIndex(at))
    val right = after.firstOrNull { new -> before.none { it.id == new.id } }
    right?.let { new -> cut?.let { edits.copyLayer(it.key, new.key) } }
    // The marks at or after the cut go with the right-hand part (R110-004).
    apply(after, if (cut != null && right != null) chapters.afterSplit(cut.id, right) else chapters)
}

/**
 * Removes the selected clip and closes the hole; the selection goes with it, in the same step.
 * The Undo toast offers that step back (RD-401).
 */
internal fun StripState.deleteSelected(id: String) {
    val after = clips.delete(id)
    if (after == clips) return
    edits.pick(null, NO_CLIP, step = false)
    apply(after, chapters.afterDeleteClip(id))
    EditorUndoToast.offer("Clip removed. The remaining clips close the gap.", edits::undo)
}

/** Puts a copy beside the selected clip and selects the copy, which is what was made. */
internal fun StripState.duplicateSelected(id: String) {
    val copyId = newClipId()
    val after = clips.duplicate(id, copyId)
    val original = clips.firstOrNull { it.id == id }
    val copy = after.firstOrNull { it.id == copyId } ?: return
    // The copy carries the original's look too (ME-215), and is selected — both inside the step.
    original?.let { edits.copyLayer(it.key, copy.key) }
    edits.pick(copyId, copy.key, step = false)
    apply(after, chapters.afterDuplicate(id, copyId, ::newChapterId))
}

/** Joins the selected clip back to the neighbour it was split from; the first one stays selected. */
internal fun StripState.joinSelected(id: String) {
    val after = clips.join(id)
    if (after == clips) return
    // Joined to the right the clip keeps its id; joined to the left, the left one's survives.
    val kept = after.firstOrNull { it.id == id } ?: clips.getOrNull(clips.indexOfFirst { it.id == id } - 1)
    edits.pick(kept?.id, kept?.key ?: NO_CLIP, step = false)
    // The clip that is gone hands its marks to the one before it, which took it in.
    val gone = clips.indexOfFirst { clip -> after.none { it.id == clip.id } }
    val into = clips.getOrNull(gone - 1)
    apply(after, if (gone > 0 && into != null) chapters.afterJoin(clips[gone].id, into.id) else chapters)
}

/**
 * A freeze of the frame under the play head, two seconds long (ME-217) — the timeline menu's
 * `Hold this frame for 2 s` (RD-301; the ❄ on the play head before). The clip it was cut from lends its look to the freeze and to its own new half. **The
 * selection is left alone** (the author, 2026-11-04): what was selected stays selected.
 */
internal fun StripState.freezeAtPlayHead() {
    val at = walk.timelineMs(clips, player.currentPositionMs)
    val source = clips.getOrNull(clips.atTimelineIndex(at))
    val splitId = newClipId()
    val after = clips.freezeAt(at, newClipId(), splitId)
    if (after == clips) return
    // Copied before the commit, so the freeze's step holds the looks (ME-221).
    after.filter { clip -> clips.none { it.id == clip.id } }.forEach { new ->
        source?.let { edits.copyLayer(it.key, new.key) }
    }
    // A freeze splits first, and the split carries the marks as any split does (R110-004).
    val right = after.firstOrNull { it.id == splitId }
    apply(after, if (source != null && right != null) chapters.afterSplit(source.id, right) else chapters)
}

/**
 * `Undo all cuts`, in the timeline's empty-place menu (RD-301; a right-click on the strip until
 * then, 2026-11-02): the cut is taken back to the whole film, as one history entry. An empty
 * list is what `TrimTool` reads as "no cut"; nothing is written when there is no cut to remove.
 * Every mark goes back onto the whole film, a duplicate's copies collapsing into one (R110-004).
 */
internal fun StripState.resetCut() {
    if (clips == wholeSource(durationMs)) return
    edits.pick(null, NO_CLIP, step = false)
    edits.preview(stripOp(wholeSource(durationMs), chapters.ontoWhole()))
    edits.commit()
}

private fun List<TrimClip>.atTimelineIndex(ms: Long): Int = atTimeline(ms)?.index ?: -1

/** `MarkupState.newShapeId`'s shape: eight characters, minted once, never reused. */
private fun newClipId(): String = UUID.randomUUID().toString().take(8)
