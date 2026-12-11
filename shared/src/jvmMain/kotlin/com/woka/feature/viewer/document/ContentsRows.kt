package com.woka.feature.viewer.document

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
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

/** One entry (`.pdf-toc-row`): its title, cut to one line, and its page; level 1 on indented and grey. */
@Composable
internal fun ContentsRow(index: Int, entry: PdfOutlineEntry, current: Boolean, onPick: (PdfLinkTarget.Place) -> Unit) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val place = entry.place
    val ink = when {
        current -> Theme.colors.accent
        entry.level == 0 -> Theme.colors.textPrimary
        else -> Theme.colors.textSecondary
    }
    val fill = if (current) Theme.colors.accentSoft else if (hovered && place != null) Theme.colors.surfaceHover else null
    val indent = if (entry.level == 0) 10.dp else 24.dp + 12.dp * (min(entry.level, DEEPEST_INDENT) - 1)
    ViewerTooltip(entry.title) {
        Row(
            modifier = Modifier.fillMaxWidth().clip(ROW_SHAPE)
                .then(if (fill != null) Modifier.background(fill) else Modifier)
                .hoverable(hover)
                .then(if (place != null) Modifier.pointerHoverIcon(PointerIcon.Hand).clickable { onPick(place) } else Modifier)
                .padding(start = indent, end = 10.dp, top = 6.dp, bottom = 6.dp)
                .semantics { selected = current }
                .testTag("$PDF_TOC_ROW_TAG${index + 1}"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicText(entry.title, Modifier.weight(1f), style = rowStyle(ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
            place?.let {
                val pageInk = if (current) Theme.colors.accent else Theme.colors.textTertiary
                BasicText("${it.page + 1}", Modifier.padding(start = 12.dp), style = TextStyle(color = pageInk, fontSize = 12.sp, fontFeatureSettings = "tnum"))
            }
        }
    }
}

internal fun rowStyle(color: Color) = TextStyle(color = color, fontSize = 13.sp)
