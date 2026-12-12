package com.woka.feature.viewer.document

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.woka.core.pdf.PdfLinkTarget
import com.woka.core.pdf.PdfOutlineEntry
import com.woka.core.ui.icons.Icons
import com.woka.core.ui.theme.Theme
import com.woka.feature.viewer.shell.ViewerTooltip
import org.jetbrains.compose.resources.painterResource
import kotlin.math.min

/** Rows past this level are indented as this one. */
private const val DEEPEST_INDENT = 4

private val ROW_SHAPE = RoundedCornerShape(7.dp)
private val FOLD_SHAPE = RoundedCornerShape(4.dp)

/** An entry's chevron, `"$PDF_TOC_FOLD_TAG$n"` counted from 1 as its row, for tests. */
const val PDF_TOC_FOLD_TAG = "pdf-toc-fold-"

/**
 * How a row is drawn: [current] marked, [focused] ringed (the keyboard's row), and [open] the state of
 * its chevron, null for an entry with none under it.
 */
internal data class ContentsRowLook(val current: Boolean, val focused: Boolean, val open: Boolean?)

/**
 * One entry (`.pdf-toc-row`): the chevron column, its title, cut to one line, and its page; level 1
 * on indented and grey. [onFold] is the chevron's click (1.1.2).
 */
@Composable
internal fun ContentsRow(
    index: Int,
    entry: PdfOutlineEntry,
    look: ContentsRowLook,
    onPick: (PdfLinkTarget.Place) -> Unit,
    onFold: () -> Unit
) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val place = entry.place
    val current = look.current
    val ink = when {
        current -> Theme.colors.accent
        entry.level == 0 -> Theme.colors.textPrimary
        else -> Theme.colors.textSecondary
    }
    val fill = if (current) Theme.colors.accentSoft else if (hovered && place != null) Theme.colors.surfaceHover else null
    // The chevron's column: the title starts where 1.1.1's did, plus the column (`.pdf-toc-fold`).
    val indent = if (entry.level == 0) 6.dp else 26.dp + 12.dp * (min(entry.level, DEEPEST_INDENT) - 1)
    ViewerTooltip(entry.title) {
        Row(
            modifier = Modifier.fillMaxWidth().clip(ROW_SHAPE)
                .then(if (fill != null) Modifier.background(fill) else Modifier)
                .then(if (look.focused) Modifier.border(2.dp, Theme.colors.accent, ROW_SHAPE) else Modifier)
                .hoverable(hover)
                .then(if (place != null) Modifier.pointerHoverIcon(PointerIcon.Hand).clickable { onPick(place) } else Modifier)
                .padding(start = indent, end = 10.dp, top = 6.dp, bottom = 6.dp)
                .semantics { selected = current }
                .testTag("$PDF_TOC_ROW_TAG${index + 1}"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FoldChevron(index, look.open, onFold)
            BasicText(entry.title, Modifier.weight(1f), style = rowStyle(ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
            place?.let {
                val pageInk = if (current) Theme.colors.accent else Theme.colors.textTertiary
                BasicText("${it.page + 1}", Modifier.padding(start = 12.dp), style = TextStyle(color = pageInk, fontSize = 12.sp, fontFeatureSettings = "tnum"))
            }
        }
    }
}

internal fun rowStyle(color: Color) = TextStyle(color = color, fontSize = 13.sp)

/** The chevron (`.pdf-toc-fold`), 16 dp: down when open, right when folded, an empty column without one. */
@Composable
private fun FoldChevron(index: Int, open: Boolean?, onFold: () -> Unit) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val box = Modifier.padding(end = 6.dp).size(16.dp)
    if (open == null) {
        Spacer(box)
        return
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = box.clip(FOLD_SHAPE)
            .background(if (hovered) Theme.colors.surfaceHover else Color.Transparent)
            .hoverable(hover)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(onClick = onFold)
            .testTag("$PDF_TOC_FOLD_TAG${index + 1}")
    ) {
        Image(
            painter = painterResource(Icons.Static.ChevronDown),
            contentDescription = if (open) "Fold" else "Unfold",
            modifier = Modifier.size(12.dp).rotate(if (open) 0f else -90f),
            colorFilter = ColorFilter.tint(if (hovered) Theme.colors.textPrimary else Theme.colors.textTertiary)
        )
    }
}
