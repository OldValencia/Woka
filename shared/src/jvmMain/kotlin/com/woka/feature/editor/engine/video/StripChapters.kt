package com.woka.feature.editor.engine.video

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import com.woka.feature.editor.core.ToolOp
import com.woka.feature.editor.tools.trim.ChapterMark
import com.woka.feature.editor.tools.trim.TrimClip
import com.woka.feature.editor.tools.trim.TrimTool
import com.woka.feature.editor.tools.trim.WHOLE_SOURCE_ID
import com.woka.feature.editor.tools.trim.chapterFrameMs
import com.woka.feature.editor.tools.trim.chaptersOf
import com.woka.feature.editor.tools.trim.cutsNothing
import com.woka.feature.editor.tools.trim.toStore
import com.woka.feature.editor.tools.trim.wholeSource
import com.woka.feature.viewer.video.engine.frameRate
import java.util.UUID

/**
 * Where the strip's chapters come from (R110-004): the marks the document states, else the
 * file's own — read once as the editor opened, every one on the whole-file clip.
 *
 * **The file's chapters are never an edit.** They are laid on the clips each time they are
 * asked for, so entering the editor pushes no step, `Cancel` writes nothing, and `Done` writes
 * a chapter list only once the marks stop being what the file's chapters give ([stripOp]).
 */
@Immutable
internal data class ChapterSource(
    val stored: List<ChapterMark>? = null,
    val embedded: List<ChapterMark> = emptyList()
)

/** The lane's passing state: the title field to focus, and a mark picked up by `Move start…`. */
@Stable
internal class ChapterLaneState {
    /** The chapter whose title field takes the focus next — a new chapter, or `Rename`. */
    var focusTitle: String? by mutableStateOf(null)

    /** Chapter [id] following the pointer (`Move start…`); the committed marks are its way back. */
    var pickedUp: String? by mutableStateOf(null)

    /** The tracks in the window: a picked-up chapter is placed by a click inside them only. */
    var tracksInWindow: Rect = Rect.Zero
}

/** The marks the strip shows and edits. */
internal val StripState.chapters: List<ChapterMark>
    get() = chaptersOf(chapterSource.stored, chapterSource.embedded, clips)

/** One frame of this film, the unit every chapter limit is in. */
internal val StripState.frameMs: Long get() = chapterFrameMs(player.frameRate())

/**
 * The op a strip edit commits: [next] and [marks] in one, so a clip edit and the marks it
 * carries are one step. A list that cuts nothing is written as no cut, and its marks move onto
 * the whole-file clip that reading it back will give — or they would point at a clip that is
 * not there. Marks the file's chapters would give anyway are written as nothing (`toStore`).
 */
internal fun StripState.stripOp(next: List<TrimClip>, marks: List<ChapterMark>): ToolOp {
    if (!next.cutsNothing(durationMs)) return TrimTool.opFor(next, marks.toStore(chapterSource.embedded, next))
    val onWhole = marks.map { mark -> if (next.any { it.id == mark.clipId }) mark.copy(clipId = WHOLE_SOURCE_ID) else mark }
    return TrimTool.opFor(emptyList(), onWhole.toStore(chapterSource.embedded, wholeSource(durationMs)))
}

/** `MarkupState.newShapeId`'s shape: eight characters, minted once, never reused. */
internal fun newChapterId(): String = UUID.randomUUID().toString().take(8)
