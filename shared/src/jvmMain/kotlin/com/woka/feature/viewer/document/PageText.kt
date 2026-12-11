package com.woka.feature.viewer.document

import com.woka.core.pdf.PdfGlyph
import java.text.Normalizer
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/** A rectangle on a page, in its points, y down. */
data class PageRect(val left: Float, val top: Float, val right: Float, val bottom: Float)

/** A gap wider than this share of a glyph's height, between glyphs on one line, is a word space. */
internal const val SPACE_GAP = 0.25f

/** How much two glyphs' heights must overlap, as a share of the shorter, to be on one line. */
private const val SAME_LINE = 0.5f

/** [text] as find compares it (R111-103): NFKC, lower case, every run of white space one space. */
fun normalisedQuery(text: String): String = normalised(text).replace(Regex("\\s+"), " ").trim()

private fun normalised(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFKC).lowercase(Locale.ROOT)

internal fun PdfGlyph.height(): Float = bottom - top

internal fun sameLine(a: PdfGlyph, b: PdfGlyph): Boolean {
    val overlap = min(a.bottom, b.bottom) - max(a.top, b.top)
    return overlap > SAME_LINE * min(a.height(), b.height())
}

/**
 * One page's text as find reads it (R111-103): its glyphs in drawing order, normalised, with a
 * space where two glyphs on one line stand apart (the PDF need not draw one) and between lines.
 * Every character remembers the glyph it came from, so a match maps back to boxes on the page.
 */
class SearchablePage(internal val glyphs: List<PdfGlyph>) {
    val hasText: Boolean = glyphs.any { it.text.isNotBlank() }
    internal val chars = StringBuilder()

    /** The glyph each character of [chars] came from; -1 for a space put in between glyphs. */
    internal val owners = ArrayList<Int>()

    init {
        var previous: PdfGlyph? = null
        glyphs.forEachIndexed { index, glyph ->
            val text = normalised(glyph.text)
            if (text.isEmpty()) return@forEachIndexed
            if (text.isBlank()) {
                space(index)
                return@forEachIndexed
            }
            previous?.let { if (!sameLine(it, glyph) || glyph.left - it.right > SPACE_GAP * glyph.height()) space(-1) }
            text.forEach { char ->
                chars.append(char)
                owners += index
            }
            previous = glyph
        }
    }

    private fun space(owner: Int) {
        if (chars.isEmpty() || chars.last() == ' ') return
        chars.append(' ')
        owners += owner
    }

    /** Every match of [query], already normalised, as one rectangle per line it spans. */
    fun find(query: String): List<List<PageRect>> {
        if (query.isEmpty()) return emptyList()
        val matches = ArrayList<List<PageRect>>()
        var from = 0
        while (true) {
            val at = chars.indexOf(query, from)
            if (at < 0) return matches
            val end = at + query.length
            matches += rectsOf((at until end).map { owners[it] }.filter { it >= 0 }.distinct())
            from = end
        }
    }

    /** The union of [indices]' boxes, a new rectangle wherever the next glyph starts another line. */
    internal fun rectsOf(indices: List<Int>): List<PageRect> {
        val rects = ArrayList<PageRect>()
        var line: PdfGlyph? = null
        for (index in indices) {
            val glyph = glyphs[index]
            val last = rects.lastOrNull()
            if (last == null || line == null || !sameLine(line, glyph)) {
                rects += PageRect(glyph.left, glyph.top, glyph.right, glyph.bottom)
                line = glyph
                continue
            }
            rects[rects.lastIndex] = PageRect(
                min(last.left, glyph.left),
                min(last.top, glyph.top),
                max(last.right, glyph.right),
                max(last.bottom, glyph.bottom)
            )
        }
        return rects
    }
}
