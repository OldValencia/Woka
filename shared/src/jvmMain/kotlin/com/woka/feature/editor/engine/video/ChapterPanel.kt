package com.woka.feature.editor.engine.video

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.woka.core.ui.icons.Icons
import com.woka.core.ui.theme.Theme
import com.woka.feature.editor.core.NO_CLIP
import com.woka.feature.editor.shell.EditorTokens
import com.woka.feature.editor.shell.TextAction
import com.woka.feature.editor.shell.WellButton
import com.woka.feature.editor.tools.trim.ChapterRange

internal const val CHAPTER_PANEL_TAG = "editor-chapter-panel"
internal const val CHAPTER_DELETE_TAG = "editor-chapter-delete"
internal const val CHAPTER_BACK_TAG = "editor-chapter-back"
internal const val CHAPTER_SAVE_TAG = "editor-chapter-save"

/**
 * The Clips tab with a chapter selected (R110-004, `chapters.js` `chapterScopeHtml` and
 * `chapterPanel`): `‹ Whole video`, the chapter's title field with its range, a note on how a
 * chapter ends and moves, `Save chapter` and `Delete chapter`. **No tool applies to a chapter**,
 * so the shell hides the tab row and the scope line while one is selected
 * (`EditorEngine.selectsAside`).
 *
 * **`Save chapter` saves nothing** the edit has not already taken (the author, 2026-12-05): it
 * leaves the chapter as `‹ Whole video` does, the close the hand looks for under the fields. Enter
 * in either field does the same.
 *
 * Read through the strip the holder lends, as `ClipPanel`'s rows are: every action is one step
 * on the timeline's own marks.
 */
@Composable
internal fun ChapterPanel(holder: VideoPlayerHolder, range: ChapterRange, withHours: Boolean) {
    val strip = holder.strip ?: return
    val id = range.markId ?: return
    Column(
        Modifier.fillMaxWidth().testTag(CHAPTER_PANEL_TAG),
        verticalArrangement = Arrangement.spacedBy(EditorTokens.Panel.groupGap)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            WholeVideoBack { strip.leaveChapter() }
            ChapterTitleField(strip, range, withHours)
        }
        BasicText(
            "A chapter runs until the next one starts. Drag its start on the timeline, or use Move start… to place it past a neighbour.",
            Modifier.padding(horizontal = 2.dp),
            style = TextStyle(color = Theme.room.muted, fontSize = 12.sp, lineHeight = 17.sp)
        )
        WellButton("Save chapter", Icons.Static.Check, CHAPTER_SAVE_TAG) { strip.leaveChapter() }
        TextAction("Delete chapter", Icons.Static.Delete, CHAPTER_DELETE_TAG) { strip.removeChapter(id) }
    }
}

/** Back to the Clips tab with nothing selected — `‹ Whole video`, `Save chapter`, Enter in a field. */
internal fun StripState.leaveChapter() = edits.pick(null, NO_CLIP)

/** `‹ Whole video` (`.clip-scope-back`): back to the Clips tab with nothing selected. */
@Composable
private fun WholeVideoBack(onClick: () -> Unit) {
    TextAction("Whole video", Icons.Static.ChevronLeft, CHAPTER_BACK_TAG, onClick = onClick)
}

/** The range the title field shows, `00:12.0 – 00:20.0`. */
internal fun ChapterRange.label(withHours: Boolean): String = "${chapterTime(startMs, withHours)} – ${chapterTime(endMs, withHours)}"

/**
 * A chapter's time to a tenth, `00:12.0`, as the prototype's `formatTime` — finer than the
 * viewer's whole seconds, because a start the lane places a frame apart from its neighbour
 * should not read as the same second twice. Hours lead only on a film that long.
 */
internal fun chapterTime(ms: Long, withHours: Boolean): String {
    val tenths = ms.coerceAtLeast(0L) / 100L
    val seconds = "${(tenths / 10L % 60L).toString().padStart(2, '0')}.${tenths % 10L}"
    val minutes = (tenths / 600L).let { if (withHours) it % 60L else it }.toString().padStart(2, '0')
    return if (withHours) "${tenths / 36_000L}:$minutes:$seconds" else "$minutes:$seconds"
}
