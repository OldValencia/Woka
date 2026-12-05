package com.woka.unit

import com.woka.feature.editor.tools.trim.ChapterMark
import com.woka.feature.editor.tools.trim.TrimClip
import com.woka.feature.editor.tools.trim.WHOLE_SOURCE_ID
import com.woka.feature.editor.tools.trim.afterDeleteClip
import com.woka.feature.editor.tools.trim.afterDuplicate
import com.woka.feature.editor.tools.trim.afterJoin
import com.woka.feature.editor.tools.trim.afterSplit
import com.woka.feature.editor.tools.trim.delete
import com.woka.feature.editor.tools.trim.duplicate
import com.woka.feature.editor.tools.trim.join
import com.woka.feature.editor.tools.trim.move
import com.woka.feature.editor.tools.trim.ontoWhole
import com.woka.feature.editor.tools.trim.placedOn
import com.woka.feature.editor.tools.trim.renamed
import com.woka.feature.editor.tools.trim.split
import com.woka.feature.editor.tools.trim.toStore
import com.woka.feature.editor.tools.trim.wholeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What the strip's clip edits do to the marks, and how the file's own chapters land (R110-004). */
class ChapterCarryTest {

    private val film = wholeSource(20_000L)
    private val marks = listOf(mark("a", 0L), mark("b", 5_000L), mark("c", 10_000L))
    private val halves = film.split(8_000L, "r")
    private val carried = marks.afterSplit(WHOLE_SOURCE_ID, halves[1])

    @Test
    fun `a split hands the marks at or after the cut to the right-hand part`() {
        assertEquals(listOf(WHOLE_SOURCE_ID, WHOLE_SOURCE_ID, "r"), carried.map { it.clipId })
        val onCut = marks.afterSplit(WHOLE_SOURCE_ID, film.split(5_000L, "r")[1])
        assertEquals("r", onCut.single { it.id == "b" }.clipId, "a mark on the cut starts the right-hand part")
    }

    @Test
    fun `moving a clip moves its chapters with it`() {
        val moved = halves.move("r", 0)
        assertEquals(listOf("0..2000 ", "2000..12000 c", "12000..17000 a", "17000..20000 b"), carried.shown(moved))
    }

    @Test
    fun `a join takes the right-hand clip's marks back`() {
        val joined = halves.join(WHOLE_SOURCE_ID)
        val back = carried.afterJoin("r", WHOLE_SOURCE_ID)
        assertEquals(marks, back)
        assertEquals(listOf("0..5000 a", "5000..10000 b", "10000..20000 c"), back.shown(joined))
    }

    @Test
    fun `a duplicate carries copies that are renamed on their own`() {
        val doubled = halves.duplicate("r", "r2")
        var next = 0
        val copied = carried.afterDuplicate("r", "r2") { "n${next++}" }
        val renamed = copied.renamed("n0", "Encore")
        assertEquals(
            listOf("0..5000 a", "5000..10000 b", "10000..22000 c", "22000..32000 Encore"),
            renamed.shown(doubled)
        )
    }

    @Test
    fun `a deleted clip takes its marks with it`() {
        val left = halves.delete("r")
        assertEquals(listOf("a", "b"), carried.afterDeleteClip("r").map { it.id })
        assertEquals(listOf("0..5000 a", "5000..8000 b"), carried.afterDeleteClip("r").shown(left))
    }

    @Test
    fun `Undo all cuts lays every mark on the whole film and a duplicate's copies collapse`() {
        val copied = carried.afterDuplicate("r", "r2") { "copy" }
        val whole = copied.ontoWhole()
        assertEquals(marks, whole)
        assertEquals(listOf("0..5000 a", "5000..10000 b", "10000..20000 c"), whole.shown(film))
    }

    @Test
    fun `the file's chapters land on a cut, a cut-away start on the next clip's edge`() {
        val cut = listOf(TrimClip("x", 0L, 4_000L), TrimClip("y", 7_000L, 20_000L, key = 1))
        val placed = marks.placedOn(cut)
        assertEquals(listOf("x", "y", "y"), placed.map { it.clipId })
        assertEquals(listOf("0..4000 a", "4000..7000 b", "7000..17000 c"), placed.shown(cut))
    }

    @Test
    fun `a duplicated range gives the file's chapter to its first copy only`() {
        val twice = listOf(TrimClip("x", 0L, 20_000L), TrimClip("x2", 0L, 20_000L, key = 1))
        assertEquals(listOf("x", "x", "x"), marks.placedOn(twice).map { it.clipId })
    }

    @Test
    fun `a reordered cut still gives each start to the clip that holds it`() {
        val reordered = listOf(TrimClip("late", 10_000L, 20_000L), TrimClip("early", 0L, 10_000L, key = 1))
        assertEquals(listOf("early", "early", "late"), marks.placedOn(reordered).map { it.clipId })
    }

    @Test
    fun `marks the file's chapters give anyway are stored as nothing, and an edit is stored`() {
        assertNull(marks.placedOn(halves).toStore(marks, halves), "a cut alone writes no chapter list")
        assertEquals(emptyList<ChapterMark>(), emptyList<ChapterMark>().toStore(marks, film), "removing every chapter is kept")
        assertEquals(marks.renamed("a", "Intro"), marks.renamed("a", "Intro").toStore(marks, film))
    }
}
