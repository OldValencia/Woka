package com.woka.unit

import com.woka.core.pdf.PdfGlyph
import com.woka.feature.viewer.document.PageRect
import com.woka.feature.viewer.document.SearchablePage
import com.woka.feature.viewer.document.normalisedQuery
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A glyph is 10 pt wide and 20 pt high; lines are 30 pt apart. */
private const val WIDTH = 10f
private const val LINE = 30f

/** A page's text as find reads it (R111-103): normalised, spaced, mapped back to boxes. */
class SearchablePageTest {

    /** [text] one glyph per character from [x] on line [line], each [gap] after the last. */
    private fun run(text: String, line: Int = 0, x: Float = 0f, gap: Float = 0f): List<PdfGlyph> =
        text.mapIndexed { index, char ->
            val left = x + index * (WIDTH + gap)
            PdfGlyph(char.toString(), left, line * LINE, left + WIDTH, line * LINE + 20f)
        }

    private fun find(glyphs: List<PdfGlyph>, query: String) = SearchablePage(glyphs).find(normalisedQuery(query))

    @Test
    fun `a word is found whatever its case`() {
        val page = run("Revenue and REVENUE")
        assertEquals(2, find(page, "revenue").size)
        assertEquals(2, find(page, "REVENUE").size)
        assertEquals(listOf(listOf(PageRect(0f, 0f, 70f, 20f))), find(run("Revenue"), "revenue"))
    }

    @Test
    fun `a ligature matches its letters`() {
        val page = listOf(PdfGlyph("ﬁ", 0f, 0f, 10f, 20f), PdfGlyph("t", 10f, 0f, 20f, 20f))
        assertEquals(listOf(listOf(PageRect(0f, 0f, 20f, 20f))), find(page, "fit"))
    }

    @Test
    fun `a gap wider than a quarter of the height is a space, a narrower one is not`() {
        val apart = run("7.2.3", gap = 0f) + run("Comments", x = 50f + 6f)
        assertEquals(1, find(apart, "7.2.3 comments").size)
        assertTrue(find(apart, "7.2.3comments").isEmpty())

        val close = run("7.2.3", gap = 0f) + run("Comments", x = 50f + 4f)
        assertEquals(1, find(close, "7.2.3comments").size)
    }

    @Test
    fun `a match across a line break is a rectangle on each line`() {
        val page = run("total", line = 0) + run("revenue", line = 1)
        val rects = find(page, "total revenue").single()
        assertEquals(listOf(PageRect(0f, 0f, 50f, 20f), PageRect(0f, 30f, 70f, 50f)), rects)
    }

    @Test
    fun `a glyph without text is skipped, and blank space is one space`() {
        val empty = run("rev") + PdfGlyph("", 30f, 0f, 40f, 20f) + run("enue", x = 30f)
        assertEquals(1, find(empty, "revenue").size)

        val spaced = run("net") + PdfGlyph(" ", 30f, 0f, 40f, 20f) + PdfGlyph("\t", 40f, 0f, 50f, 20f) + run("sales", x = 50f)
        assertEquals(1, find(spaced, "net   sales").size)
    }

    @Test
    fun `a page with only blank glyphs, or none, has no text`() {
        assertFalse(SearchablePage(emptyList()).hasText)
        assertFalse(SearchablePage(listOf(PdfGlyph(" ", 0f, 0f, 10f, 20f))).hasText)
        assertTrue(SearchablePage(run("a")).hasText)
        assertTrue(find(run("abc"), "  ").isEmpty())
    }

    @Test
    fun `matches do not overlap`() {
        assertEquals(2, find(run("aaaa"), "aa").size)
    }
}
