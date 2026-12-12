package com.woka.feature.viewer.document

import com.woka.core.pdf.PdfGlyph
import java.text.Normalizer
import kotlin.math.max

/** How far outside a glyph's box a press still lands on it, in points. */
private const val HIT_SLACK = 2f

/** How much more a vertical distance counts than a horizontal one, finding the nearest glyph. */
private const val LINE_WEIGHT = 4f

/** The ligatures U+FB00–FB06, copied as their letters. */
private val LIGATURES = '\uFB00'..'\uFB06'

private fun PdfGlyph.drawn(): Boolean = text.isNotBlank()

/** How far the point is from [glyph]'s box, a line away counting [LINE_WEIGHT] times a glyph away. */
private fun distance(glyph: PdfGlyph, x: Float, y: Float): Float {
    val across = max(max(glyph.left - x, x - glyph.right), 0f)
    val down = max(max(glyph.top - y, y - glyph.bottom), 0f)
    return across + LINE_WEIGHT * down
}

/** The nearest glyph whose box, [HIT_SLACK] wider on every side, holds the point; null off the text. */
fun SearchablePage.glyphAt(x: Float, y: Float): Int? = glyphs.indices.filter { index ->
    val glyph = glyphs[index]
    glyph.drawn() &&
        x >= glyph.left - HIT_SLACK &&
        x <= glyph.right + HIT_SLACK &&
        y >= glyph.top - HIT_SLACK &&
        y <= glyph.bottom + HIT_SLACK
}.minByOrNull { distance(glyphs[it], x, y) }

/** The glyph nearest the point; null with no text. */
fun SearchablePage.nearestGlyph(x: Float, y: Float): Int? =
    glyphs.indices.filter { glyphs[it].drawn() }.minByOrNull { distance(glyphs[it], x, y) }

/** The word [glyph] is in: the letters and digits on either side of it, as the page strings them. */
fun SearchablePage.wordAt(glyph: Int): IntRange {
    val at = owners.indexOf(glyph)
    if (at < 0 || !chars[at].isLetterOrDigit()) return glyph..glyph
    var first = at
    var last = at
    while (first > 0 && chars[first - 1].isLetterOrDigit()) first--
    while (last < chars.lastIndex && chars[last + 1].isLetterOrDigit()) last++
    val inWord = (first..last).map { owners[it] }.filter { it >= 0 }
    return inWord.min()..inWord.max()
}

/**
 * The line [glyph] is on (a triple-click, 1.1.2): the glyphs either side of it, in drawing order,
 * on its line, the spaces between them taken in and not those at the ends. A line, not a
 * paragraph: a PDF holds no paragraphs, and guessing them from gaps fails in columns and tables.
 */
fun SearchablePage.lineAt(glyph: Int): IntRange {
    val on = glyphs[glyph]
    val inLine = { index: Int -> !glyphs[index].drawn() || sameLine(glyphs[index], on) }
    var first = glyph
    var last = glyph
    while (first > 0 && inLine(first - 1)) first--
    while (last < glyphs.lastIndex && inLine(last + 1)) last++
    while (first < glyph && !glyphs[first].drawn()) first++
    while (last > glyph && !glyphs[last].drawn()) last--
    return first..last
}

/** The selection over [range] as a rectangle per line, in the page's points. */
fun SearchablePage.selectionRects(range: IntRange): List<PageRect> = rectsOf(range.filter { glyphs[it].drawn() })

/**
 * The text of [range] as it is copied (R111-129): the glyphs' own text, a space where find puts one,
 * a line break between lines, and the ligatures as their letters.
 */
fun SearchablePage.textOf(range: IntRange): String {
    val out = StringBuilder()
    var previous: PdfGlyph? = null
    for (index in range) {
        val glyph = glyphs[index]
        if (glyph.text.isEmpty()) continue
        if (!glyph.drawn()) {
            if (out.isNotEmpty() && !out.last().isWhitespace()) out.append(' ')
            continue
        }
        previous?.let {
            if (!sameLine(it, glyph)) {
                while (out.endsWith(" ")) out.setLength(out.length - 1)
                out.append('\n')
            } else if (glyph.left - it.right > SPACE_GAP * glyph.height() && !out.endsWith(" ")) {
                out.append(' ')
            }
        }
        glyph.text.forEach { char ->
            if (char in LIGATURES) out.append(Normalizer.normalize(char.toString(), Normalizer.Form.NFKC)) else out.append(char)
        }
        previous = glyph
    }
    return out.toString().trim()
}
