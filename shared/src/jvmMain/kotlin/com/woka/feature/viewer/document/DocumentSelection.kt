package com.woka.feature.viewer.document

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import com.woka.core.ui.theme.Theme
import kotlin.math.max
import kotlin.math.min

/** A page's selection, `"$PDF_SELECTION_TAG$page"` counted from 1, for tests. */
const val PDF_SELECTION_TAG = "pdf-selection-"

/** A selection is drawn this much wider than its glyphs on every side, in points, as find's hits are. */
private const val SELECTION_PAD = 1f

/** A glyph of a page, an end of the selection: ordered as the pages read, by page, then drawing order. */
@Immutable
data class PageGlyph(val page: Int, val glyph: Int) : Comparable<PageGlyph> {
    override fun compareTo(other: PageGlyph): Int = compareValuesBy(this, other, { it.page }, { it.glyph })
}

/**
 * The text selected in an open PDF (R111-129): a run of glyphs in drawing order from [anchor] to
 * [focus], both included, over as many pages as it reaches (1.1.2), every page between them whole.
 * It is held in glyph indices, so zoom and Pages across keep it.
 */
@Stable
class DocumentSelection {
    var anchor by mutableStateOf<PageGlyph?>(null)
        private set
    var focus by mutableStateOf<PageGlyph?>(null)
        private set

    /** A press on text that becomes a selection once it drags; the stage follows it (`selectAcross`). */
    var pressed: PageGlyph? = null

    /** The last click on text: where a Shift+click selects from with nothing selected (1.1.2). */
    var caret: PageGlyph? = null

    /** Where the right click opened the selection's menu; null while it is shut. */
    var menu by mutableStateOf<PageMenuAt?>(null)

    /** A right click on a page without the selection: its menu, Copy page (R111-110). */
    var pageMenu by mutableStateOf<PageMenuAt?>(null)

    /** The pages the selection is on; empty without one. */
    val pages: IntRange
        get() {
            val a = anchor ?: return IntRange.EMPTY
            val f = focus ?: return IntRange.EMPTY
            return min(a.page, f.page)..max(a.page, f.page)
        }

    /** What is selected of page [page]'s [count] glyphs; null when the selection is not on it. */
    fun rangeOn(page: Int, count: Int): IntRange? {
        val a = anchor ?: return null
        val f = focus ?: return null
        val first = minOf(a, f)
        val last = maxOf(a, f)
        if (page !in first.page..last.page || count == 0) return null
        val from = if (page == first.page) first.glyph else 0
        // Select all ends at the last page's end, its glyphs not counted yet: past them, the last.
        val to = if (page == last.page) min(last.glyph, count - 1) else count - 1
        return from..to
    }

    fun start(page: Int, glyph: Int) {
        anchor = PageGlyph(page, glyph)
        focus = anchor
        menu = null
    }

    fun moveTo(page: Int, glyph: Int) {
        focus = PageGlyph(page, glyph)
    }

    /** From [from] to [to], as a Shift+click and select all make it. */
    fun extend(from: PageGlyph, to: PageGlyph) {
        anchor = from
        focus = to
        menu = null
    }

    fun select(page: Int, glyphs: IntRange) {
        start(page, glyphs.first)
        focus = PageGlyph(page, glyphs.last)
    }

    fun clear() {
        anchor = null
        focus = null
        menu = null
    }

    /**
     * The selected text, as it is copied, while every page of it is read: each page's, joined by a
     * line break (1.1.2). Null with nothing selected, or while a page of it is not read.
     */
    fun text(texts: PageTexts): String? {
        val parts = pages.map { page ->
            val text = texts.cached(page) ?: return null
            // A page without text holds nothing of it, and adds nothing.
            rangeOn(page, text.glyphs.size)?.let { text.textOf(it) }.orEmpty()
        }
        return parts.filter { it.isNotEmpty() }.joinToString("\n").takeIf { it.isNotEmpty() }
    }
}

/** Page [page]'s part of the selection over its bitmap, a rectangle per line, under find's hits. */
@Composable
internal fun BoxScope.SelectionLayer(selection: DocumentSelection, page: Int, texts: PageTexts, scale: Float) {
    val text = texts.cached(page) ?: return
    val range = selection.rangeOn(page, text.glyphs.size) ?: return
    val rects = text.selectionRects(range)
    Canvas(Modifier.fillMaxSize().testTag("$PDF_SELECTION_TAG${page + 1}")) {
        for (rect in rects) {
            drawRoundRect(
                color = Theme.viewer.pageSelection,
                topLeft = Offset((rect.left - SELECTION_PAD) * scale, (rect.top - SELECTION_PAD) * scale),
                size = Size((rect.right - rect.left + 2 * SELECTION_PAD) * scale, (rect.bottom - rect.top + 2 * SELECTION_PAD) * scale),
                cornerRadius = CornerRadius(2 * scale)
            )
        }
    }
}
