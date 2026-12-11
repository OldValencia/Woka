package com.woka.unit

import com.woka.core.pdf.PdfLinkTarget
import com.woka.core.pdf.PdfOutlineEntry
import com.woka.core.pdf.cleanTitle
import com.woka.feature.viewer.document.DocumentContents
import com.woka.feature.viewer.document.currentEntry
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Contents' model (R111-131): which entry is current, a title as shown, reading once. */
class DocumentContentsTest {

    private fun entry(title: String, page: Int?) = PdfOutlineEntry(0, title, page?.let { PdfLinkTarget.Place(it, null) })

    private val outline = listOf(
        entry("Cover", 2),
        entry("No place", null),
        entry("Part one", 4),
        entry("Chapter 1", 4),
        entry("Part two", 9)
    )

    @Test
    fun `the current entry is the last one whose page is at most the page in view`() {
        assertNull(currentEntry(outline, 0), "before the first entry's page")
        assertEquals(0, currentEntry(outline, 3), "between two entries: the earlier")
        assertEquals(3, currentEntry(outline, 4), "two on one page: the later")
        assertEquals(3, currentEntry(outline, 8))
        assertEquals(4, currentEntry(outline, 20))
        assertNull(currentEntry(emptyList(), 5))
    }

    @Test
    fun `a title is shown on one line, trimmed, and a blank one is Untitled`() {
        assertEquals("Cubic Bézier curves", cleanTitle(" Cubic\tBézier\n\n curves\u0000"))
        assertEquals("Untitled", cleanTitle(" \t "))
        assertEquals("Untitled", cleanTitle(""))
    }

    @Test
    fun `the outline is read once, and one that cannot be read lists nothing`() = runBlocking {
        var reads = 0
        val contents = DocumentContents {
            reads++
            null
        }
        assertNull(contents.entries)
        contents.load()
        contents.load()
        assertEquals(emptyList(), contents.entries)
        assertEquals(1, reads)
    }
}
