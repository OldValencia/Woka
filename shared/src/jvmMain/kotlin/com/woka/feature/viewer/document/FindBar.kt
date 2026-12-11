package com.woka.feature.viewer.document

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.woka.core.ui.theme.Theme
import com.woka.feature.viewer.shell.MediaViewerState

/** The bar and its parts, tagged for tests. */
const val PDF_FIND_BAR_TAG = "pdf-find-bar"
const val PDF_FIND_FIELD_TAG = "pdf-find-field"
const val PDF_FIND_COUNT_TAG = "pdf-find-count"
const val PDF_FIND_DONE_TAG = "pdf-find-done"

private val BAR_SHAPE = RoundedCornerShape(12.dp)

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
        // A selection's text, when it opened the bar (R111-129), is searched for.
        state.findSeed?.let { find.query = it }
        state.findSeed = null
        field = TextFieldValue(find.query, TextRange(0, find.query.length))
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
