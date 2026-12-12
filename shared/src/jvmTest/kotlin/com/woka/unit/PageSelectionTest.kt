package com.woka.unit

import com.woka.core.pdf.PdfGlyph
import com.woka.feature.viewer.document.PageRect
import com.woka.feature.viewer.document.SearchablePage
import com.woka.feature.viewer.document.findLabel
import com.woka.feature.viewer.document.glyphAt
import com.woka.feature.viewer.document.lineAt
import com.woka.feature.viewer.document.nearestGlyph
import com.woka.feature.viewer.document.selectionRects
import com.woka.feature.viewer.document.textOf
import com.woka.feature.viewer.document.wordAt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** A glyph is 10 pt wide and 20 pt high; lines are 30 pt apart. */
private const val WIDTH = 10f
private const val LINE = 30f

/** A page's selection as R111-129 reads it: which glyph, which word, which text, which rectangles. */
class PageSelectionTest {

    /** [text] one glyph per character from [x] on line [line], each [gap] after the last. */
    private fun run(text: String, line: Int = 0, x: Float = 0f, gap: Float = 0f): List<PdfGlyph> =
        text.mapIndexed { index, char ->
            val left = x + index * (WIDTH + gap)
            PdfGlyph(char.toString(), left, line * LINE, left + WIDTH, line * LINE + 20f)
        }

    /** "Net sales," on line 0, "rose 4%" on line 1, the space drawn as a glyph. */
    private val page = SearchablePage(run("Net sales,") + run("rose 4%", line = 1))

    @Test
    fun `a press lands on a glyph, with slack, and misses the margin`() {
        assertEquals(0, page.glyphAt(5f, 10f))
        assertEquals(1, page.glyphAt(11f, 10f))
        assertEquals(0, page.glyphAt(-1.5f, 10f))
        assertNull(page.glyphAt(-5f, 10f))
        assertNull(page.glyphAt(5f, 70f))
        assertNull(page.glyphAt(35f, 10f), "the drawn space is not text")
    }

    @Test
    fun `the nearest glyph stays on the pointer's line`() {
        assertEquals(9, page.nearestGlyph(500f, 10f), "far right of line 0 is its last glyph")
        assertEquals(10, page.nearestGlyph(-40f, 40f), "far left of line 1 is its first glyph")
        assertEquals(16, page.nearestGlyph(68f, 200f), "below the text is the last line")
        assertNull(SearchablePage(emptyList()).nearestGlyph(0f, 0f))
    }

    @Test
    fun `a word stops at spaces and punctuation`() {
        assertEquals(4..8, page.wordAt(6), "sales")
        assertEquals(0..2, page.wordAt(0), "Net")
        assertEquals(9..9, page.wordAt(9), "the comma alone")
        assertEquals(15..15, page.wordAt(15), "4")
    }

    @Test
    fun `the copied text keeps its case and puts in spaces and line breaks`() {
        assertEquals("Net sales,\nrose 4%", page.textOf(0..16))
        assertEquals("sales,\nrose", page.textOf(4..13))

        val apart = SearchablePage(run("7.2.3") + run("Comments", x = 56f))
        assertEquals("7.2.3 Comments", apart.textOf(0..12))

        val narrow = SearchablePage(listOf(PdfGlyph("a", 0f, 0f, 10f, 20f), PdfGlyph(" ", 10f, 0f, 12f, 20f), PdfGlyph("b", 12f, 0f, 22f, 20f)))
        assertEquals("a b", narrow.textOf(0..2), "a space glyph narrower than a gap is still a space")

        val ligature = SearchablePage(listOf(PdfGlyph("ﬁ", 0f, 0f, 10f, 20f), PdfGlyph("t", 10f, 0f, 20f, 20f)))
        assertEquals("fit", ligature.textOf(0..1))
    }

    @Test
    fun `a selection is a rectangle per line`() {
        assertEquals(
            listOf(PageRect(40f, 0f, 100f, 20f), PageRect(0f, 30f, 40f, 50f)),
            page.selectionRects(4..13)
        )
    }

    @Test
    fun `Find quotes the selection, cut at 20 characters`() {
        assertEquals("Find “Revenue”", findLabel("Revenue"))
        assertEquals("Find “Net sales, rose”", findLabel("Net sales,\nrose"))
        assertEquals("Find “The quick brown fox…”", findLabel("The quick brown fox jumps over the lazy dog"))
    }

    @Test
    fun `a triple-click's line is the glyphs on it, the end spaces left out (1_1_2)`() {
        assertEquals(0..9, page.lineAt(6), "Net sales,")
        assertEquals(10..16, page.lineAt(10), "rose 4%")
        val spaced = SearchablePage(listOf(PdfGlyph(" ", 0f, 0f, 10f, 20f)) + run("ab", x = 10f) + listOf(PdfGlyph(" ", 30f, 0f, 40f, 20f)) + run("c", line = 1))
        assertEquals(1..2, spaced.lineAt(1), "the spaces at either end are not the line's")
    }
}
