package com.woka.feature.editor.tools.trim

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

/**
 * Where a chapter starts, and what it is called (R110-004): a mark on the film's **content** —
 * clip [clipId] at source millisecond [sourceMs] — never on the result's clock.
 *
 * **Only the start is stored.** A chapter runs until the next one starts, or to the film's end,
 * so chapters can neither overlap nor leave a gap, and no edit has an end to keep in step. An
 * earlier draft made every clip a chapter; it was dropped (the author, 2026-12-04) because each
 * cut made for trimming became an unwanted chapter and a join had to ask which title to keep.
 *
 * **Kept on the content, so clip edits carry it** (`ChapterMarks.kt`): a moved clip takes its
 * marks along, a speed change rescales where they land, and a trim hides a mark rather than
 * deleting it, so restoring the edge brings the chapter back.
 */
@Immutable
@Serializable
data class ChapterMark(
    /** Minted once and never reused, as `TrimClip.id` is: the lane's selection is keyed on it. */
    val id: String,
    val clipId: String,
    val sourceMs: Long,
    /** Empty is a valid title, shown as "Untitled"; clearing a title never deletes the chapter. */
    val title: String = ""
)

/**
 * One chapter on the result, in result milliseconds — what the viewer lists and the render
 * writes. Derived from the marks and the clips every time, never stored.
 *
 * [markId] is null for the untitled lead from 0 to the first mark: the viewer and the render
 * name the whole film, so the stretch nobody has named yet is a chapter there too.
 */
@Immutable
data class ChapterRange(
    val startMs: Long,
    val endMs: Long,
    val title: String,
    val markId: String?
)

/** What an empty title reads as wherever a chapter is named (R110-004). */
const val UNTITLED_CHAPTER = "Untitled"
