package com.woka.feature.editor.engine.video

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.woka.core.ui.theme.Theme
import com.woka.feature.editor.EditorUndoToast
import com.woka.feature.editor.shell.LocalCanvasKeys
import com.woka.feature.editor.tools.trim.ChapterRange
import com.woka.feature.editor.tools.trim.totalMs

internal const val CHAPTER_START_TAG = "editor-chapter-start"

private val FIELD_SHAPE = RoundedCornerShape(6.dp)

/**
 * `Starts at`, the title card's second row (R110-004, the author 2026-12-05): the chapter's start
 * typed rather than dragged — the one way to place it exactly on a long film, where a frame is a
 * fraction of a pixel. **Leaving the field applies it** as one step, past the neighbours if
 * asked, as `Move start…` does, and Enter applies it and leaves the chapter, as `Save chapter`
 * does; Esc puts back what it held. A time no chapter can start at is refused with the reason,
 * and the field shows the start it kept.
 *
 * It takes every key while focused, as the title field does (`CanvasKeys.typing`).
 */
@Composable
internal fun ChapterStartField(strip: StripState, range: ChapterRange, withHours: Boolean) {
    val id = range.markId ?: return
    val room = Theme.room
    val keys = LocalCanvasKeys.current
    val focusManager = LocalFocusManager.current
    val shown = chapterTime(range.startMs, withHours)
    var text by remember(id, shown) { mutableStateOf(shown) }
    var focused by remember { mutableStateOf(false) }
    val apply: (String) -> Boolean = { typed -> typed.trim() == shown || strip.startChapterAt(id, typed, withHours).also { if (!it) text = shown } }
    val leave = leavingWith(focusManager, strip) { focused = false }
    // Another chapter or clip selected mid-edit rebuilds the panel without a blur: applied as it goes.
    val latest by rememberUpdatedState(text)
    val applyLatest by rememberUpdatedState(apply)
    DisposableEffect(keys, id) {
        onDispose {
            if (focused) keys?.typing = false
            if (focused) applyLatest(latest)
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        BasicText("Starts at", style = TextStyle(color = room.muted, fontSize = 11.sp))
        BasicTextField(
            value = text,
            onValueChange = { text = it },
            singleLine = true,
            textStyle = TimelineTokens.badge.copy(color = room.text, textAlign = TextAlign.End),
            cursorBrush = SolidColor(room.text),
            modifier = Modifier
                .width(START_FIELD_WIDTH)
                .background(if (focused) room.well2 else room.well, FIELD_SHAPE)
                .border(1.dp, if (focused) room.accentLine else room.line, FIELD_SHAPE)
                .padding(horizontal = 7.dp, vertical = 3.dp)
                .onFocusChanged {
                    if (focused && !it.isFocused) apply(text)
                    focused = it.isFocused
                    keys?.typing = it.isFocused
                }
                .onPreviewKeyEvent { event ->
                    val down = event.type == KeyEventType.KeyDown
                    val enter = event.key == Key.Enter || event.key == Key.NumPadEnter
                    val escape = event.key == Key.Escape
                    if (down && escape) text = shown
                    if (down && escape) focusManager.clearFocus()
                    // A refused start keeps the field, focused, on the start it kept.
                    if (down && enter && apply(text)) leave()
                    enter || escape
                }
                .testTag(CHAPTER_START_TAG)
        )
    }
}

/**
 * Enter's way out of a chapter field: the field is marked unfocused first, so the blur that
 * follows does not apply it a second time, then the chapter is left as `Save chapter` leaves it.
 */
internal fun leavingWith(focusManager: FocusManager, strip: StripState, unfocus: () -> Unit): () -> Unit = {
    unfocus()
    focusManager.clearFocus()
    strip.leaveChapter()
}

/** Room for `1:03:43.6` and a caret. */
private val START_FIELD_WIDTH = 92.dp

/** Chapter [id] moved to the time [typed] says, or the reason it was not; true if it moved. */
private fun StripState.startChapterAt(id: String, typed: String, withHours: Boolean): Boolean {
    val at = parseChapterTime(typed)
    return when {
        at == null -> false.also { EditorUndoToast.say("Type a time like 1:05.5, or seconds.") }
        at >= clips.totalMs() -> false.also { EditorUndoToast.say("The video ends at ${chapterTime(clips.totalMs(), withHours)}.") }
        else -> moveChapterTo(id, at)
    }
}

/**
 * A typed time in milliseconds — `h:mm:ss.f`, `m:ss.f` or plain seconds, the fraction to the
 * millisecond — or null for anything else. Minutes and seconds after a colon are under 60.
 */
internal fun parseChapterTime(typed: String): Long? {
    val parts = typed.trim().split(':')
    if (parts.size > 3 || !parts.last().matches(SECONDS) || parts.dropLast(1).any { !it.matches(WHOLE) }) return null
    val (whole, fraction) = parts.last().split('.').let { it[0] to it.getOrElse(1) { "" } }
    val seconds = whole.toLong()
    val units = parts.dropLast(1).map { it.toLong() }
    if (units.isNotEmpty() && seconds >= 60L || units.size == 2 && units[1] >= 60L) return null
    val minutes = units.fold(0L) { total, unit -> total * 60L + unit }
    return (minutes * 60L + seconds) * 1_000L + fraction.padEnd(3, '0').take(3).toLong()
}

private val SECONDS = Regex("""\d+(\.\d*)?""")
private val WHOLE = Regex("""\d+""")
