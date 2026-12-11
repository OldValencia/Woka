package com.woka.feature.viewer.document

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.woka.core.pdf.PdfLinkTarget
import com.woka.core.pdf.PdfOutlineEntry
import com.woka.core.ui.theme.Theme
import kotlin.math.max

/** The panel and a row, `"$PDF_TOC_ROW_TAG$n"` counted from 1, for tests. */
const val PDF_CONTENTS_PANEL_TAG = "pdf-contents-panel"
const val PDF_TOC_ROW_TAG = "pdf-toc-row-"

/** The panel leaves this much of the stage's height below it (`.pdf-contents-panel`). */
private val ROOM_BELOW = 212.dp
private val PANEL_SHAPE = RoundedCornerShape(12.dp)

/** Rows kept above the current one when the panel opens on it. */
private const val ROWS_ABOVE = 3

/**
 * The outline panel (`.pdf-contents-panel`, `#viewer/pdf-contents`): 12 dp in from the stage's left
 * and 16 dp from its top, 264 dp wide, scrolling inside. [entries] null while the outline is read;
 * [current] marked, and scrolled into view when the panel opens.
 */
@Composable
internal fun ContentsPanel(
    entries: List<PdfOutlineEntry>?,
    current: Int?,
    onPick: (PdfLinkTarget.Place) -> Unit,
    onClose: () -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val list = rememberLazyListState()
        LaunchedEffect(entries != null) {
            if (current != null) list.scrollToItem(max(0, current - ROWS_ABOVE))
        }
        LazyColumn(
            state = list,
            modifier = Modifier
                .padding(start = 12.dp, top = 16.dp)
                .width(264.dp)
                .heightIn(max = (maxHeight - ROOM_BELOW).coerceAtLeast(120.dp))
                .background(Theme.colors.glass, PANEL_SHAPE)
                .border(1.dp, Theme.colors.border, PANEL_SHAPE)
                .padding(6.dp)
                .testTag(PDF_CONTENTS_PANEL_TAG)
        ) {
            item { ContentsHeading(onClose) }
            if (entries?.isEmpty() == true) {
                item { BasicText("This PDF has no contents.", Modifier.padding(8.dp, 10.dp), style = rowStyle(Theme.colors.textSecondary)) }
            }
            itemsIndexed(entries.orEmpty()) { index, entry -> ContentsRow(index, entry, index == current, onPick) }
        }
    }
}
