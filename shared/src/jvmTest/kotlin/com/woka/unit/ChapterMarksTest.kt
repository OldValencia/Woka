package com.woka.unit

import com.woka.feature.editor.tools.trim.ChapterMark
import com.woka.feature.editor.tools.trim.ChapterRange
import com.woka.feature.editor.tools.trim.TrimClip
import com.woka.feature.editor.tools.trim.WHOLE_SOURCE_ID
import com.woka.feature.editor.tools.trim.addAt
import com.woka.feature.editor.tools.trim.deleteChapter
import com.woka.feature.editor.tools.trim.isFreeAt
import com.woka.feature.editor.tools.trim.merge
import com.woka.feature.editor.tools.trim.onResult
import com.woka.feature.editor.tools.trim.trimStart
import com.woka.feature.editor.tools.trim.wholeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** One frame at 25 fps. */
internal const val FRAME = 40L

internal fun mark(id: String, sourceMs: Long, clip: String = WHOLE_SOURCE_ID, title: String = id) =
    ChapterMark(id, clip, sourceMs, title)

/** The result as `start..end title` lines — a failure then reads as the lane would. */
internal fun List<ChapterMark>.shown(clips: List<TrimClip>): List<String> =
    onResult(clips, FRAME).map { "${it.startMs}..${it.endMs} ${it.title}" }

/** The model's rules where a mark lands (R110-004); the clip edits are `ChapterCarryTest`'s. */
class ChapterMarksTest {

    private val film = wholeSource(20_000L)
    private val marks = listOf(mark("a", 0L), mark("b", 5_000L), mark("c", 10_000L))

    @Test
    fun `trimming 6 s off the front hides the first chapter and starts the next on the new edge`() {
        val trimmed = film.trimStart(WHOLE_SOURCE_ID, 6_000L)
        assertEquals(listOf("0..4000 b", "4000..14000 c"), marks.shown(trimmed))
    }

    @Test
    fun `restoring the edge brings the hidden chapter back`() {
        val restored = film.trimStart(WHOLE_SOURCE_ID, 6_000L).trimStart(WHOLE_SOURCE_ID, 0L)
        assertEquals(listOf("0..5000 a", "5000..10000 b", "10000..20000 c"), marks.shown(restored))
    }

    @Test
    fun `two marks trimmed onto one edge show only the later one`() {
        val trimmed = film.trimStart(WHOLE_SOURCE_ID, 12_000L)
        val late = marks + mark("d", 15_000L)
        assertEquals(listOf("0..3000 c", "3000..8000 d"), late.shown(trimmed))
    }

    @Test
    fun `a clip at 2x lands its marks at half the distance`() {
        val fast = listOf(TrimClip("x", 0L, 10_000L, speed = 2f), TrimClip("y", 10_000L, 20_000L, key = 1))
        val on = listOf(mark("a", 4_000L, "x"), mark("b", 12_000L, "y"))
        assertEquals(listOf("0..2000 ", "2000..7000 a", "7000..15000 b"), on.shown(fast))
    }

    @Test
    fun `a mark in a freeze lands at the start of the hold`() {
        val held = listOf(TrimClip("x", 0L, 5_000L), TrimClip("f", 5_000L, 5_000L, key = 1, holdMs = 2_000L))
        assertEquals(listOf("0..5000 ", "5000..7000 f"), listOf(mark("f", 5_000L, "f")).shown(held))
    }

    @Test
    fun `a mark on the last frame is hidden and none may be added there`() {
        val last = listOf(mark("a", 0L), mark("z", 19_970L))
        assertEquals(listOf("0..20000 a"), last.shown(film))
        assertFalse(emptyList<ChapterMark>().isFreeAt(film, 19_999L, FRAME))
        assertFalse(emptyList<ChapterMark>().isFreeAt(film, 20_000L - FRAME, FRAME))
        assertTrue(emptyList<ChapterMark>().isFreeAt(film, 20_000L - FRAME - 1L, FRAME))
    }

    @Test
    fun `no chapter may start within a frame of another`() {
        assertFalse(marks.isFreeAt(film, 5_000L + FRAME - 1L, FRAME))
        assertTrue(marks.isFreeAt(film, 5_000L + FRAME, FRAME))
        assertTrue(marks.isFreeAt(film, 5_010L, FRAME, except = "b"), "a mark is not in its own way")
    }

    @Test
    fun `merging keeps the earlier chapter, forwards and backwards`() {
        assertEquals(listOf("0..10000 a", "10000..20000 c"), marks.merge(film, FRAME, "a", withNext = true).shown(film))
        assertEquals(listOf("0..10000 a", "10000..20000 c"), marks.merge(film, FRAME, "b", withNext = false).shown(film))
        assertEquals(marks, marks.merge(film, FRAME, "a", withNext = false), "the first chapter has nothing before it")
        assertEquals(marks, marks.merge(film, FRAME, "c", withNext = true), "the last chapter has nothing after it")
    }

    @Test
    fun `deleting a chapter lets the one before run on, and the first turns back into the lead`() {
        assertEquals(listOf("0..10000 a", "10000..20000 c"), marks.deleteChapter("b").shown(film))
        assertEquals(listOf("0..5000 ", "5000..10000 b", "10000..20000 c"), marks.deleteChapter("a").shown(film))
    }

    @Test
    fun `the untitled lead appears only when the first mark is later than 0`() {
        assertEquals(ChapterRange(0L, 5_000L, "", null), marks.drop(1).onResult(film, FRAME).first())
        assertTrue(marks.onResult(film, FRAME).none { it.markId == null })
        assertEquals(emptyList(), emptyList<ChapterMark>().onResult(film, FRAME), "no marks, no chapters")
    }

    @Test
    fun `a mark added on the play head lands there, untitled, on the clip that plays`() {
        val cut = listOf(TrimClip("x", 0L, 5_000L), TrimClip("y", 8_000L, 20_000L, key = 1))
        val added = emptyList<ChapterMark>().addAt(cut, 6_000L, "n")
        assertEquals(ChapterMark("n", "y", 9_000L), added.single())
        assertEquals(listOf("0..6000 ", "6000..17000 "), added.shown(cut))
    }
}
