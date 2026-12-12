package com.woka.feature.viewer.document

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.woka.core.pdf.PdfLinkTarget
import com.woka.core.ui.icons.Icons
import com.woka.core.ui.theme.Theme
import org.jetbrains.compose.resources.painterResource
import kotlin.math.max

/** The panel and a row, `"$PDF_TOC_ROW_TAG$n"` counted from 1, for tests. */
const val PDF_CONTENTS_PANEL_TAG = "pdf-contents-panel"
const val PDF_TOC_ROW_TAG = "pdf-toc-row-"

/** The panel leaves this much of the stage's height below it (`.pdf-contents-panel`). */
private val ROOM_BELOW = 212.dp
private val PANEL_SHAPE = RoundedCornerShape(12.dp)
private val PANEL_START = 12.dp
private val PANEL_WIDTH = 264.dp

/** Where the panel ends from the stage's left edge: what is centred over the pages starts here. */
internal val CONTENTS_PANEL_END = PANEL_START + PANEL_WIDTH

/** Rows kept above the current one when the panel opens on it. */
private const val ROWS_ABOVE = 3

/**
 * The outline panel (`.pdf-contents-panel`, `#viewer/pdf-contents`): 12 dp in from the stage's left
 * and 16 dp from its top, 264 dp wide. The heading stays and the rows scroll under it (the author,
 * 2026-12-11). The rows are the unfolded ones (1.1.2); the entry for [page] is marked, or the shown
 * one it is folded under, and the row with the keyboard is ringed and kept in view.
 */
@Composable
internal fun ContentsPanel(
    contents: DocumentContents,
    page: Int,
    onPick: (PdfLinkTarget.Place) -> Unit,
    onClose: () -> Unit
) {
    val entries = contents.entries
    val rows = entries?.shownRows(contents.unfolded).orEmpty()
    val current = entries?.shownCurrent(contents.markedEntry(page), rows)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val list = rememberLazyListState()
        val focused = contents.focus?.let { rows.indexOf(it) }?.takeIf { it >= 0 }
        LaunchedEffect(focused) { if (focused != null) list.keepInView(focused) }
        Column(
            modifier = Modifier
                .padding(start = PANEL_START, top = 16.dp)
                .width(PANEL_WIDTH)
                .heightIn(max = (maxHeight - ROOM_BELOW).coerceAtLeast(120.dp))
                .background(Theme.colors.glass, PANEL_SHAPE)
                .border(1.dp, Theme.colors.border, PANEL_SHAPE)
                .padding(6.dp)
                .testTag(PDF_CONTENTS_PANEL_TAG)
        ) {
            ContentsHeading(onClose)
            LazyColumn(state = list, modifier = Modifier.weight(1f, fill = false)) {
                if (entries?.isEmpty() == true) {
                    item { BasicText("This PDF has no contents.", Modifier.padding(8.dp, 10.dp), style = rowStyle(Theme.colors.textSecondary)) }
                }
                items(rows, key = { it }) { index ->
                    val all = entries.orEmpty()
                    // An entry with entries under it: open or folded; null without any.
                    val open = if (all.hasChildren(index)) index in contents.unfolded else null
                    val look = ContentsRowLook(index == current, index == contents.focus, open)
                    ContentsRow(index, all[index], look, onPick) { contents.toggle(index) }
                }
            }
        }
    }
}

@Composable
internal fun ContentsHeading(onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        BasicText("Contents", style = rowStyle(Theme.colors.textPrimary).copy(fontWeight = FontWeight.SemiBold))
        Spacer(Modifier.weight(1f))
        Box(
            Modifier.size(24.dp).clip(CircleShape).pointerHoverIcon(PointerIcon.Hand).clickable(onClick = onClose),
            contentAlignment = Alignment.Center
        ) {
            Image(painterResource(Icons.Static.Close), "Close Contents", Modifier.size(12.dp), colorFilter = ColorFilter.tint(Theme.colors.textSecondary))
        }
    }
}

/** Scrolls the list so row [at] is whole in view: the least scroll, or [ROWS_ABOVE] rows above it from afar. */
private suspend fun LazyListState.keepInView(at: Int) {
    val info = layoutInfo
    val item = info.visibleItemsInfo.firstOrNull { it.index == at }
    when {
        item == null -> scrollToItem(max(0, at - ROWS_ABOVE))
        item.offset < info.viewportStartOffset -> scrollBy((item.offset - info.viewportStartOffset).toFloat())
        item.offset + item.size > info.viewportEndOffset -> scrollBy((item.offset + item.size - info.viewportEndOffset).toFloat())
    }
}
