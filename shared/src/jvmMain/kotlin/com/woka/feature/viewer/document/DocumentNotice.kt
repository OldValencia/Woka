package com.woka.feature.viewer.document

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.woka.core.pdf.PdfRestriction
import com.woka.core.ui.icons.Icons
import com.woka.core.ui.theme.Theme
import org.jetbrains.compose.resources.painterResource

/** The notice and its button, tagged for tests. */
const val RESTRICTION_NOTICE_TAG = "pdf-notice"
const val RESTRICTION_OK_TAG = "pdf-notice-ok"

private val NOTICE_SHAPE = RoundedCornerShape(12.dp)
private val BUTTON_SHAPE = RoundedCornerShape(8.dp)

/**
 * What the owner restricted, in the order printing, copying text, changes, and that Woka does not
 * enforce it (`#viewer/lease`, decision 2026-12-10).
 */
fun restrictionNotice(restrictions: Set<PdfRestriction>): String {
    val names = PdfRestriction.entries.filter { it in restrictions }.map { it.noticeName() }
    val list = when (names.size) {
        0, 1 -> names.joinToString()
        else -> names.dropLast(1).joinToString(", ") + " and " + names.last()
    }
    val these = if (names.size == 1) "this restriction" else "these restrictions"
    return "The owner of this PDF restricted $list. Woka shows it fully and does not enforce $these."
}

private fun PdfRestriction.noticeName(): String = when (this) {
    PdfRestriction.Printing -> "printing"
    PdfRestriction.CopyingText -> "copying text"
    PdfRestriction.Changes -> "changes"
}

/**
 * The notice over the pages (`.pdf-notice`): glass, the shield in the accent, the sentence and a
 * quiet `OK` that hides it (R111-128).
 */
@Composable
internal fun RestrictionNotice(
    restrictions: Set<PdfRestriction>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .padding(16.dp)
            .widthIn(max = 620.dp)
            .background(Theme.colors.glass, NOTICE_SHAPE)
            .border(1.dp, Theme.colors.border, NOTICE_SHAPE)
            .testTag(RESTRICTION_NOTICE_TAG)
            .padding(start = 14.dp, top = 8.dp, end = 8.dp, bottom = 8.dp)
    ) {
        Image(
            painter = painterResource(Icons.Static.Shield),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            colorFilter = ColorFilter.tint(Theme.colors.accent)
        )
        BasicText(
            text = restrictionNotice(restrictions),
            style = TextStyle(Theme.colors.textPrimary, 13.sp, lineHeight = 18.sp),
            modifier = Modifier.weight(1f)
        )
        QuietButton("OK", RESTRICTION_OK_TAG, onDismiss)
    }
}

/** `.quiet`: secondary text on nothing, the hover's wash behind it; the notice's `OK`, find's `Done`. */
@Composable
internal fun QuietButton(text: String, tag: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    BasicText(
        text = text,
        style = TextStyle(Theme.colors.textSecondary, 13.sp),
        modifier = Modifier
            .clip(BUTTON_SHAPE)
            .background(if (hovered) Theme.colors.surfaceHover else Color.Transparent)
            .hoverable(interaction)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(onClick = onClick)
            .testTag(tag)
            .padding(horizontal = 14.dp, vertical = 5.dp)
    )
}
