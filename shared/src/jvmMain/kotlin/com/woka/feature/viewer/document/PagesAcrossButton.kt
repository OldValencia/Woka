package com.woka.feature.viewer.document

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.woka.core.data.MediaItem
import com.woka.core.ui.components.SegmentedControl
import com.woka.core.ui.icons.Icons
import com.woka.core.ui.theme.Theme
import com.woka.feature.viewer.shell.MediaViewerState
import com.woka.feature.viewer.shell.ViewerTooltip
import com.woka.feature.viewer.shell.openFind
import org.jetbrains.compose.resources.painterResource

/** The pill's button and its popover, tagged for tests. */
const val PAGES_ACROSS_TAG = "pages-across"
const val PAGES_ACROSS_MENU_TAG = "pages-across-menu"

private const val TITLE = "Pages across"
private val MENU_SHAPE = RoundedCornerShape(12.dp)

/**
 * How many pages a row of the open PDF holds, and how to change it (R111-120); whether find's bar
 * is open, and how to open it (R111-103); whether Contents is offered and open, and its toggle (R111-131).
 */
@Immutable
data class PagesAcrossControl(
    val value: Int,
    val finding: Boolean = false,
    val onFind: () -> Unit = {},
    val contents: Boolean = false,
    val hasContents: Boolean = false,
    val onContents: () -> Unit = {},
    val onChange: (Int) -> Unit
)

/** The control for the open file: a PDF's, wired to the viewer's state; nothing for the rest or a locked PDF. */
fun pagesAcrossFor(state: MediaViewerState, item: MediaItem?): PagesAcrossControl? {
    if (item !is MediaItem.Document || state.documentLocked) return null
    return PagesAcrossControl(
        value = state.pagesAcross,
        finding = state.finding,
        onFind = { state.openFind() },
        contents = state.contents,
        hasContents = state.hasContents,
        onContents = { state.contents = !state.contents }
    ) { state.pagesAcross = it }
}

/**
 * Pages across, in the pill after the size control (`#pdf-across`): two pages side by side, opening
 * a popover with 1–4. A pick closes it; the stage keeps the page in view.
 */
@Composable
fun PagesAcrossButton(control: PagesAcrossControl) {
    var open by remember { mutableStateOf(false) }
    var anchorHeight by remember { mutableStateOf(0) }
    val gapPx = with(LocalDensity.current) { 6.dp.roundToPx() }

    Box(modifier = Modifier.onSizeChanged { anchorHeight = it.height }) {
        ViewerTooltip(TITLE) {
            Box(
                modifier = Modifier.size(24.dp).clip(CircleShape).pointerHoverIcon(PointerIcon.Hand)
                    .clickable { open = !open }
                    .testTag(PAGES_ACROSS_TAG),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(Icons.Static.PagesAcross),
                    contentDescription = TITLE,
                    modifier = Modifier.size(16.dp),
                    colorFilter = ColorFilter.tint(if (open) Theme.colors.accentFolders else Theme.colors.textPrimary)
                )
            }
        }
        if (open) {
            Popup(
                alignment = Alignment.TopCenter,
                offset = IntOffset(0, anchorHeight + gapPx),
                onDismissRequest = { open = false },
                // Focusable for the reason `SizeControl` gives: hover would blink through it.
                properties = PopupProperties(focusable = true)
            ) {
                PagesAcrossMenu(control.value) {
                    control.onChange(it)
                    open = false
                }
            }
        }
    }
}

@Composable
private fun PagesAcrossMenu(selected: Int, onSelect: (Int) -> Unit) {
    Column(
        modifier = Modifier
            .width(244.dp)
            .shadow(12.dp, MENU_SHAPE, spotColor = Color.Black.copy(alpha = 0.15f))
            .clip(MENU_SHAPE)
            .background(Theme.colors.surface)
            .border(1.dp, Theme.colors.border, MENU_SHAPE)
            .padding(14.dp)
            .testTag(PAGES_ACROSS_MENU_TAG),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        BasicText(
            text = TITLE,
            style = TextStyle(color = Theme.colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        )
        SegmentedControl(
            options = (1..MAX_ACROSS).map { it.toString() },
            selected = selected.toString(),
            onSelect = { onSelect(it.toInt()) }
        )
    }
}
