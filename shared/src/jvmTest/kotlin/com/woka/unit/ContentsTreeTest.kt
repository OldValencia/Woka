package com.woka.unit

import com.woka.core.pdf.PdfLinkTarget
import com.woka.core.pdf.PdfOutlineEntry
import com.woka.feature.viewer.document.DocumentContents
import com.woka.feature.viewer.document.TreeFocus
import com.woka.feature.viewer.document.TreeKey
import com.woka.feature.viewer.document.branchOf
import com.woka.feature.viewer.document.shownCurrent
import com.woka.feature.viewer.document.shownRows
import com.woka.feature.viewer.document.step
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private fun entry(level: Int, page: Int) = PdfOutlineEntry(level, "e$page", PdfLinkTarget.Place(page, null))

/**
 * 0 A ─ 1 A1 ─ 2 A1a
 *     └ 3 A2
 * 4 B
 * 5 C ─ 6 C1
 */
private val outline = listOf(entry(0, 0), entry(1, 1), entry(2, 2), entry(1, 3), entry(0, 4), entry(0, 5), entry(1, 6))

/** Contents that fold, and its keys (1.1.2, `#viewer/pdf-contents-keys`). */
class ContentsTreeTest {

    @Test
    fun `folded entries hide everything under them`() {
        assertEquals(listOf(0, 4, 5), outline.shownRows(emptySet()))
        assertEquals(listOf(0, 1, 3, 4, 5), outline.shownRows(setOf(0)))
        assertEquals(listOf(0, 1, 2, 3, 4, 5), outline.shownRows(setOf(0, 1)))
        assertEquals(listOf(0, 4, 5), outline.shownRows(setOf(1)), "unfolded under a folded entry is still hidden")
        assertEquals(setOf(0, 1), outline.branchOf(2))
        assertEquals(emptySet(), outline.branchOf(4))
    }

    @Test
    fun `the entry in view inside a folded branch is marked by its shown parent`() {
        assertEquals(0, outline.shownCurrent(2, outline.shownRows(emptySet())))
        assertEquals(1, outline.shownCurrent(2, outline.shownRows(setOf(0))))
        assertEquals(2, outline.shownCurrent(2, outline.shownRows(setOf(0, 1))))
        assertNull(outline.shownCurrent(null, outline.shownRows(emptySet())))
    }

    @Test
    fun `arrows move over the shown rows, Home and End go to the ends`() {
        val open = setOf(0)
        assertEquals(TreeFocus(1, open), outline.step(0, open, TreeKey.Down))
        assertEquals(TreeFocus(4, open), outline.step(3, open, TreeKey.Down), "A1a is folded: skipped")
        assertEquals(TreeFocus(0, open), outline.step(0, open, TreeKey.Up))
        assertEquals(TreeFocus(5, open), outline.step(5, open, TreeKey.Down))
        assertEquals(TreeFocus(0, open), outline.step(4, open, TreeKey.Home))
        assertEquals(TreeFocus(5, open), outline.step(1, open, TreeKey.End))
    }

    @Test
    fun `right unfolds then steps in, left folds then steps out`() {
        assertEquals(TreeFocus(5, setOf(5)), outline.step(5, emptySet(), TreeKey.Right))
        assertEquals(TreeFocus(6, setOf(5)), outline.step(5, setOf(5), TreeKey.Right))
        assertEquals(TreeFocus(4, emptySet()), outline.step(4, emptySet(), TreeKey.Right), "B has nothing under it")
        assertEquals(TreeFocus(5, setOf(5)), outline.step(6, setOf(5), TreeKey.Left))
        assertEquals(TreeFocus(5, emptySet()), outline.step(5, setOf(5), TreeKey.Left))
        assertEquals(TreeFocus(4, emptySet()), outline.step(4, emptySet(), TreeKey.Left), "top level: stays")
    }

    @Test
    fun `each opening unfolds the branch in view and keeps the reader's folds`() = runBlocking {
        val contents = DocumentContents { outline }
        contents.load()
        contents.opened(page = 2)
        assertEquals(setOf(0, 1), contents.unfolded)
        assertEquals(2, contents.focus)
        contents.toggle(5)
        contents.toggle(1)
        contents.opened(page = 4)
        assertEquals(setOf(0, 5), contents.unfolded, "what the reader folded and unfolded stays")
        assertEquals(4, contents.focus)
        contents.opened(page = 2)
        assertEquals(setOf(0, 1, 5), contents.unfolded, "the branch in view unfolds again")
    }

    @Test
    fun `a jump's entry is marked while its page is on screen, then the page in view's again`() = runBlocking {
        val contents = DocumentContents { outline }
        contents.load()
        assertEquals(2, contents.markedEntry(page = 2))
        contents.jumped(PdfLinkTarget.Place(3, null))
        contents.shown(0..1)
        assertEquals(3, contents.markedEntry(page = 2), "not on screen yet: the jump is under way")
        contents.shown(2..3)
        assertEquals(3, contents.markedEntry(page = 2), "two across: page 3's entry, though page 2 is in view")
        contents.shown(4..5)
        assertEquals(4, contents.markedEntry(page = 4), "its page left the screen")
        contents.shown(2..3)
        assertEquals(2, contents.markedEntry(page = 2), "back on screen, it is no longer picked")
        contents.jumped(PdfLinkTarget.Place(3, 99f))
        assertEquals(2, contents.markedEntry(page = 2), "no entry points exactly there")
    }
}
