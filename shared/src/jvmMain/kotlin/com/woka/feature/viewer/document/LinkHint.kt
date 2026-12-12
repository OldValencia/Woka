package com.woka.feature.viewer.document

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import com.woka.core.pdf.PdfLinkTarget
import com.woka.core.ui.theme.Theme
import kotlin.math.roundToInt

/** The hint over a link, for tests. */
const val PDF_LINK_HINT_TAG = "pdf-link-hint"

/** The hint sits this far under the pointer, as `ViewerTooltip`'s does. */
private val HINT_DROP = 24.dp

private val HINT_SHAPE = RoundedCornerShape(6.dp)

/** Where the link under the pointer on page [page] goes, at once, in `ViewerTooltip`'s look. */
@Composable
internal fun LinkHint(page: Int, links: DocumentLinks) {
    val hover = links.hover?.takeIf { it.page == page } ?: return
    val drop = with(LocalDensity.current) { HINT_DROP.roundToPx() }
    Popup(offset = IntOffset(hover.at.x.roundToInt(), hover.at.y.roundToInt() + drop)) {
        Box(
            modifier = Modifier
                .shadow(4.dp, HINT_SHAPE)
                .background(Theme.colors.surfaceElevated, HINT_SHAPE)
                .border(1.dp, Theme.colors.border, HINT_SHAPE)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            BasicText(
                hintOf(hover.link.target),
                modifier = Modifier.testTag(PDF_LINK_HINT_TAG),
                style = TextStyle(color = Theme.colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium),
                maxLines = 1
            )
        }
    }
}

/**
 * Scrolls to where a followed link points: the target page's row at the top of the stage, and the
 * destination's height at the top when it gives one. Sideways stays where it is. A jump that
 * remembers first keeps the row at the top and how far into it, named by [pageInView] (R111-134).
 */
@Composable
internal fun LinkJumpEffect(links: DocumentLinks, view: DocumentView, pageInView: Int) {
    val current by rememberUpdatedState(view)
    val page by rememberUpdatedState(pageInView)
    LaunchedEffect(links.jump) {
        val jump = links.jump ?: return@LaunchedEffect
        val target = jump.target
        val shown = current
        if (target.page !in shown.rows.pages.indices) return@LaunchedEffect
        if (jump.remembers) {
            val row = shown.list.firstVisibleItemIndex
            val into = shown.list.firstVisibleItemScrollOffset / shown.scale
            links.back = LinkBack(PdfLinkTarget.Place(shown.rows.pagesIn(row).first, into), page + 1)
        }
        val top = (target.top ?: 0f) * shown.scale
        shown.list.scrollToItem(shown.rows.rowOf(target.page), top.roundToInt().coerceAtLeast(0))
    }
}
