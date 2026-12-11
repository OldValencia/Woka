package com.woka.feature.viewer.document

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.woka.core.ui.icons.Icons
import com.woka.core.ui.theme.Theme
import org.jetbrains.compose.resources.painterResource
import kotlin.math.roundToInt

/** A page's matches, `"$PDF_HITS_TAG$page"` counted from 1, and the other parts, for tests. */
const val PDF_HITS_TAG = "pdf-hits-"
const val PDF_NO_TEXT_TAG = "pdf-no-text-"
const val PDF_FIND_NEXT_TAG = "pdf-find-next"
const val PDF_FIND_PREVIOUS_TAG = "pdf-find-previous"

/** A match is drawn this much wider than its glyphs on every side, in points. */
private const val HIT_PAD = 1f
private val LABEL_SHAPE = RoundedCornerShape(10.dp)

/** Previous and next, 28 dp: up and down, live from two matches on. */
@Composable
internal fun FindStepButtons(find: DocumentFind) {
    val live = find.hits.size >= 2
    StepButton(180f, live, PDF_FIND_PREVIOUS_TAG) { find.previous() }
    StepButton(0f, live, PDF_FIND_NEXT_TAG) { find.next() }
}

@Composable
private fun StepButton(turn: Float, live: Boolean, tag: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .alpha(if (live) 1f else 0.35f)
            .pointerHoverIcon(if (live) PointerIcon.Hand else PointerIcon.Default)
            .clickable(enabled = live, onClick = onClick)
            .testTag(tag)
    ) {
        Image(
            painter = painterResource(Icons.Static.ChevronDown),
            contentDescription = null,
            modifier = Modifier.size(16.dp).rotate(turn),
            colorFilter = ColorFilter.tint(Theme.colors.textSecondary)
        )
    }
}

/**
 * Page [page]'s matches over its bitmap, the current one stronger (`mark.pdf-hit`), and "No text
 * on this page" on a page that has none while the bar is open (R111-103).
 */
@Composable
internal fun BoxScope.FindHits(find: DocumentFind?, page: Int, scale: Float) {
    find ?: return
    val hits = find.hits.filter { it.page == page }
    val current = find.current
    if (hits.isNotEmpty()) {
        Canvas(Modifier.fillMaxSize().testTag("$PDF_HITS_TAG${page + 1}")) {
            for (hit in hits) {
                val color = if (hit == current) Theme.viewer.matchCurrent else Theme.viewer.matchFill
                for (rect in hit.rects) {
                    drawRoundRect(
                        color = color,
                        topLeft = Offset((rect.left - HIT_PAD) * scale, (rect.top - HIT_PAD) * scale),
                        size = Size((rect.right - rect.left + 2 * HIT_PAD) * scale, (rect.bottom - rect.top + 2 * HIT_PAD) * scale),
                        cornerRadius = CornerRadius(2 * scale)
                    )
                }
            }
        }
    }
    if (page in find.withoutText) {
        BasicText(
            text = "No text on this page",
            style = TextStyle(Theme.colors.textSecondary, 12.sp, fontWeight = FontWeight.SemiBold),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
                .background(Theme.colors.glass, LABEL_SHAPE)
                .border(1.dp, Theme.colors.border, LABEL_SHAPE)
                .padding(horizontal = 10.dp, vertical = 4.dp)
                .testTag("$PDF_NO_TEXT_TAG${page + 1}")
        )
    }
}

/**
 * Scrolls the current match into view whenever find asks: its row with the match a third of the
 * way down the stage, and sideways to its middle when the row is wider than the stage. The row's
 * pages are centred in the list's width less [insetsPx], [insetStartPx] of it on the left.
 */
@Composable
internal fun FindRevealEffect(find: DocumentFind, view: DocumentView, stageWidth: Int, insetStartPx: Int, insetsPx: Int, density: Float) {
    val current by rememberUpdatedState(view)
    LaunchedEffect(find.reveals) {
        val hit = find.current ?: return@LaunchedEffect
        val rect = hit.rects.firstOrNull() ?: return@LaunchedEffect
        val shown = current
        val rows = shown.rows
        val scale = shown.scale
        val row = rows.rowOf(hit.page)
        val viewport = shown.list.layoutInfo.viewportSize.height
        shown.list.scrollToItem(row, (rect.top * scale - viewport / 3f).roundToInt().coerceAtLeast(0))
        val sideways = shown.sideways
        if (sideways.maxValue <= 0) return@LaunchedEffect
        val gap = PAGE_GAP_DP * density
        val pages = rows.pagesIn(row)
        val pagesWidth = pages.sumOf { rows.pages[it].widthPt.toDouble() }.toFloat() * scale + gap * (pages.count() - 1)
        var left = insetStartPx + (sideways.maxValue + stageWidth - insetsPx - pagesWidth) / 2f
        for (before in pages.first until hit.page) left += rows.pages[before].widthPt * scale + gap
        val middle = left + (rect.left + rect.right) / 2f * scale
        sideways.scrollTo((middle - stageWidth / 2f).roundToInt().coerceIn(0, sideways.maxValue))
    }
}
