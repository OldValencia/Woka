package com.woka.feature.editor.engine.video

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.woka.core.ui.icons.Icons
import com.woka.core.ui.theme.Theme
import com.woka.feature.editor.shell.LocalCanvasKeys
import com.woka.feature.editor.tools.trim.ChapterRange
import com.woka.feature.editor.tools.trim.UNTITLED_CHAPTER
import org.jetbrains.compose.resources.painterResource

internal const val CHAPTER_TITLE_TAG = "editor-chapter-title"

private val CARD_SHAPE = RoundedCornerShape(11.dp)

/**
 * `.chapter-title` (R110-004): "Chapter title" over the chapter's range, then the title itself,
 * "Untitled" standing in while it is empty, then its `Starts at` (`ChapterStartField`). **Leaving
 * the title applies it** as one step, and Enter applies it and leaves the chapter, as `Save
 * chapter` does; Esc puts back what it held. Clearing a title keeps the chapter.
 *
 * The field takes **every** key while focused (`CanvasKeys.typing`): the editor's keys are read
 * at the window root before focus, and its S, Space and Backspace would otherwise split the film,
 * play it and delete the chapter under the caret.
 */
@Composable
internal fun ChapterTitleField(strip: StripState, range: ChapterRange, withHours: Boolean) {
    val id = range.markId ?: return
    val room = Theme.room
    val keys = LocalCanvasKeys.current
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var text by remember(id, range.title) { mutableStateOf(TextFieldValue(range.title)) }
    var focused by remember { mutableStateOf(false) }
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val leave = leavingWith(focusManager, strip) { focused = false }
    LaunchedEffect(strip.lane.focusTitle, id) {
        if (strip.lane.focusTitle != id) return@LaunchedEffect
        strip.lane.focusTitle = null
        text = text.copy(selection = TextRange(0, text.text.length))
        focus.requestFocus()
    }
    // Another chapter or clip selected mid-word rebuilds the panel without a blur: the title typed
    // so far is applied as it goes, as the prototype's `blur()` on a timeline press does.
    val latest by rememberUpdatedState(text.text)
    DisposableEffect(keys, id) {
        onDispose {
            keys?.typing = false
            if (focused) strip.renameChapter(id, latest)
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .background(if (focused || hovered) room.well2 else room.well, CARD_SHAPE)
            .border(1.dp, if (focused) room.accentLine else room.line, CARD_SHAPE)
            .hoverable(hover)
            .padding(start = 11.dp, top = 9.dp, end = 11.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            BasicText("Chapter title", style = TextStyle(color = room.muted, fontSize = 11.sp))
            BasicText(range.label(withHours), style = TimelineTokens.badge.copy(color = room.muted))
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) {
                if (text.text.isEmpty()) BasicText(UNTITLED_CHAPTER, style = TextStyle(color = room.muted, fontSize = 15.sp))
                BasicTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    textStyle = TextStyle(color = room.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                    cursorBrush = SolidColor(room.text),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focus)
                        .onFocusChanged {
                            if (focused && !it.isFocused) strip.renameChapter(id, text.text)
                            focused = it.isFocused
                            keys?.typing = it.isFocused
                        }
                        .onPreviewKeyEvent { event ->
                            val down = event.type == KeyEventType.KeyDown
                            val enter = event.key == Key.Enter || event.key == Key.NumPadEnter
                            val escape = event.key == Key.Escape
                            if (down && escape) text = TextFieldValue(range.title)
                            if (down && escape) focusManager.clearFocus()
                            if (down && enter) strip.renameChapter(id, text.text)
                            if (down && enter) leave()
                            enter || escape
                        }
                        .testTag(CHAPTER_TITLE_TAG)
                )
            }
            Image(
                painterResource(Icons.Static.PencilLine), null, Modifier.size(15.dp),
                colorFilter = ColorFilter.tint(if (focused) room.accent else room.muted)
            )
        }
        ChapterStartField(strip, range, withHours)
    }
}
