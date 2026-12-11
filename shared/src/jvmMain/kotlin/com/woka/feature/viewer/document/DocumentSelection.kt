package com.woka.feature.viewer.document

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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

/**
 * The text selected on one page of an open PDF (R111-129): a run of glyphs in drawing order, from
 * [anchor] to [focus], both included. It is held in glyph indices, so zoom and Pages across keep it.
 */
@Stable
class DocumentSelection {
    var page by mutableStateOf<Int?>(null)
        private set
    var anchor by mutableIntStateOf(0)
        private set
    var focus by mutableIntStateOf(0)
        private set

    /** Where the right click opened the menu, in the selected page's sheet; null while it is shut. */
    var menuAt by mutableStateOf<Offset?>(null)

    /** A right click on a page without the selection: its menu, Copy page (R111-110). */
    var pageMenu by mutableStateOf<PageMenuAt?>(null)

    val range: IntRange get() = min(anchor, focus)..max(anchor, focus)

    fun start(page: Int, glyph: Int) {
        this.page = page
        anchor = glyph
        focus = glyph
        menuAt = null
    }

    fun moveTo(glyph: Int) {
        focus = glyph
    }

    fun select(page: Int, glyphs: IntRange) {
        start(page, glyphs.first)
        focus = glyphs.last
    }

    fun clear() {
        page = null
        menuAt = null
    }

    /** The selected text as it is copied, or null with nothing selected or the page's text not read. */
    fun text(texts: PageTexts): String? {
        val on = page ?: return null
        return texts.cached(on)?.textOf(range)?.takeIf { it.isNotEmpty() }
    }
}

/**
 * What goes over a sheet besides its pixels: find's hits while [finding], the selection, the
 * selection's menu actions, and the links (R111-130); and how the pixels are drawn, darkened with
 * their [pictures] as they are while [night] (R111-132). One per file, copied when [finding] or
 * [night] changes.
 */
data class PageMarks(
    val find: DocumentFind,
    val texts: PageTexts,
    val selection: DocumentSelection,
    val links: DocumentLinks,
    val finding: Boolean = false,
    val onCopy: () -> Unit,
    val onFind: () -> Unit,
    val onCopyPage: (Int) -> Unit = {},
    val pictures: PagePictures,
    val night: Boolean = false
)

/** Where a page's menu opened: page [page], at [at] in its sheet. */
data class PageMenuAt(val page: Int, val at: Offset)

/** Page [page]'s selection over its bitmap, a rectangle per line, under find's hits. */
@Composable
internal fun BoxScope.SelectionLayer(selection: DocumentSelection, page: Int, texts: PageTexts, scale: Float) {
    if (selection.page != page) return
    val text = texts.cached(page) ?: return
    val rects = text.selectionRects(selection.range)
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
