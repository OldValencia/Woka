package com.woka.feature.viewer.document

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.woka.core.ui.icons.Icons
import com.woka.core.ui.theme.Theme
import com.woka.feature.viewer.shell.MediaViewerState
import org.jetbrains.compose.resources.painterResource

/** The bar and its parts, tagged for tests. */
const val PDF_FIND_BAR_TAG = "pdf-find-bar"
const val PDF_FIND_FIELD_TAG = "pdf-find-field"
const val PDF_FIND_COUNT_TAG = "pdf-find-count"
const val PDF_FIND_DONE_TAG = "pdf-find-done"

private val BAR_SHAPE = RoundedCornerShape(12.dp)
private val FIELD_SHAPE = RoundedCornerShape(8.dp)

/**
 * Find over a PDF's pages (`.pdf-find-bar`, R111-103): glass, top-right, in the page position's
 * place. The field, the count, previous and next, `Done`. Ctrl+F focuses the field and selects
 * what is in it; Enter and Shift+Enter step, Esc closes.
 */
@Composable
internal fun FindBar(find: DocumentFind, state: MediaViewerState, modifier: Modifier = Modifier) {
    val focus = remember { FocusRequester() }
    var field by remember { mutableStateOf(TextFieldValue(find.query)) }
    LaunchedEffect(state.findEvent.seq) {
        field = field.copy(selection = TextRange(0, field.text.length))
        focus.requestFocus()
    }
    // A field that leaves the screen reports no focus change: the viewer's keys come back here.
    DisposableEffect(Unit) { onDispose { state.typing = false } }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .padding(16.dp)
            .background(Theme.colors.glass, BAR_SHAPE)
            .border(1.dp, Theme.colors.border, BAR_SHAPE)
            .testTag(PDF_FIND_BAR_TAG)
            .padding(horizontal = 6.dp, vertical = 5.dp)
    ) {
        FindField(field, focus, state, find) {
            field = it
            find.query = it.text
        }
        BasicText(
            text = find.status(),
            style = TextStyle(Theme.colors.textSecondary, 12.sp, textAlign = TextAlign.Center, fontFeatureSettings = "tnum"),
            modifier = Modifier.widthIn(min = 64.dp).padding(horizontal = 6.dp).testTag(PDF_FIND_COUNT_TAG)
        )
        FindStepButtons(find)
        QuietButton("Done", PDF_FIND_DONE_TAG) { state.finding = false }
    }
}

/** `.pdf-find-field`: the magnifier and the field on the hover's wash, 28 dp high. */
@Composable
private fun FindField(
    value: TextFieldValue,
    focus: FocusRequester,
    state: MediaViewerState,
    find: DocumentFind,
    onChange: (TextFieldValue) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .height(28.dp)
            .background(Theme.colors.surfaceHover, FIELD_SHAPE)
            .padding(horizontal = 8.dp)
    ) {
        Image(
            painter = painterResource(Icons.Static.Search),
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            colorFilter = ColorFilter.tint(Theme.colors.textSecondary)
        )
        val style = TextStyle(Theme.colors.textPrimary, 13.sp)
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = style,
            cursorBrush = SolidColor(Theme.colors.accent),
            modifier = Modifier
                .width(170.dp)
                .focusRequester(focus)
                .onFocusChanged { state.typing = it.isFocused }
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.Enter, Key.NumPadEnter -> if (event.isShiftPressed) find.previous() else find.next()
                        Key.Escape -> state.finding = false
                        else -> return@onPreviewKeyEvent false
                    }
                    true
                }
                .testTag(PDF_FIND_FIELD_TAG),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.text.isEmpty()) BasicText("Find in this PDF", style = style.copy(color = Theme.colors.textTertiary))
                    inner()
                }
            }
        )
    }
}
