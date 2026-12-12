package com.woka.feature.viewer.document

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import com.woka.core.ui.icons.Icons
import com.woka.core.ui.theme.Theme
import com.woka.feature.viewer.shell.MediaViewerState
import org.jetbrains.compose.resources.painterResource

/** The notice and its parts, tagged for tests. */
const val PDF_BACK_NOTICE_TAG = "pdf-back"
const val PDF_BACK_GO_TAG = "pdf-back-go"
const val PDF_BACK_CLOSE_TAG = "pdf-back-close"

/** Under the page position (`.pdf-back`), and lower under find's bar while it is open. */
private val UNDER_POSITION = 52.dp
private val UNDER_FIND = 64.dp

/** Find's bar's look: `FindBar.kt`'s shape is private, the value is the same, not a new token. */
private val NOTICE_SHAPE = RoundedCornerShape(12.dp)
private val PART_SHAPE = RoundedCornerShape(8.dp)
private val KEY_SHAPE = RoundedCornerShape(5.dp)

/**
 * The way back after a jump (R111-134, `#viewer/pdf-back`): while [links] offers one, the notice is
 * top-right over the pages; it and Alt+← ([MediaViewerState.goBack]) scroll back, its × closes it.
 */
@Composable
internal fun BackNoticeOf(links: DocumentLinks, state: MediaViewerState, modifier: Modifier = Modifier) {
    val back = links.back
    SideEffect { state.canGoBack = back != null }
    DisposableEffect(links) { onDispose { state.canGoBack = false } }
    val asked = remember(links) { state.goBack.seq }
    LaunchedEffect(links, state.goBack.seq) {
        if (state.goBack.seq != asked) links.goBack()
    }
    back ?: return
    val top = if (state.finding) UNDER_FIND else UNDER_POSITION
    BackNotice(back, { links.goBack() }, { links.back = null }, modifier.padding(top = top, end = 16.dp))
}

@Composable
private fun BackNotice(back: LinkBack, onBack: () -> Unit, onClose: () -> Unit, modifier: Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .background(Theme.colors.glass, NOTICE_SHAPE)
            .border(1.dp, Theme.colors.border, NOTICE_SHAPE)
            .testTag(PDF_BACK_NOTICE_TAG)
            .padding(4.dp)
    ) {
        NoticePart(PDF_BACK_GO_TAG, onBack, Modifier.padding(start = 6.dp, end = 10.dp)) {
            Image(painterResource(Icons.Static.ChevronLeft), null, Modifier.size(14.dp), colorFilter = ColorFilter.tint(Theme.colors.accent))
            BasicText("Back to page ${back.page}", style = TextStyle(Theme.colors.textPrimary, 13.sp))
            BasicText(
                "Alt+←",
                style = TextStyle(Theme.colors.textSecondary, 11.sp),
                modifier = Modifier.border(1.dp, Theme.colors.border, KEY_SHAPE).padding(horizontal = 6.dp, vertical = 1.dp)
            )
        }
        NoticePart(PDF_BACK_CLOSE_TAG, onClose, Modifier.size(28.dp)) {
            Image(painterResource(Icons.Static.Close), "Close", Modifier.size(12.dp), colorFilter = ColorFilter.tint(Theme.colors.textSecondary))
        }
    }
}

/** A 28 dp high part that takes a click, with the hover's wash (`.pdf-back-go`, the ×). */
@Composable
private fun NoticePart(tag: String, onClick: () -> Unit, inner: Modifier, content: @Composable () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(PART_SHAPE)
            .background(if (hovered) Theme.colors.surfaceHover else Color.Transparent)
            .hoverable(interaction)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = inner.padding(vertical = 5.dp)
        ) { content() }
    }
}
