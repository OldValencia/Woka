package com.woka.unit

import androidx.compose.ui.unit.IntSize
import com.woka.core.ui.image.EditedChapter
import com.woka.feature.editor.engine.video.FoldHeader
import com.woka.feature.editor.engine.video.resultChapters
import com.woka.feature.editor.tools.trim.ChapterMark
import com.woka.feature.editor.tools.trim.TrimClip
import com.woka.feature.editor.tools.trim.WHOLE_SOURCE_ID
import com.woka.feature.viewer.shell.slider.WHOLE_TRACK
import com.woka.feature.viewer.video.chapterSegments
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Chapters on a cut film's slider and ⚙ list (reported 2026-11-04: a two-split `mkv` lost both
 * its chapters and the bar itself), laid on the result since R110-004 by the editor's own rule.
 */
class ChapterSegmentsTest {

    private val own = listOf(ChapterMark("embedded-0", WHOLE_SOURCE_ID, 0L, "One"), ChapterMark("embedded-1", WHOLE_SOURCE_ID, 4_000L, "Two"))

    private fun header(chapters: List<ChapterMark>) = FoldHeader(IntSize(16, 16), 10_000L, null, chapters)

    @Test
    fun `a cut film without chapters still has a whole track`() {
        val cut = listOf(TrimClip("a", 0L, 5_000L))
        val chapters = resultChapters(null, cut, header(emptyList()))
        assertEquals(emptyList(), chapters)
        assertEquals(WHOLE_TRACK, chapterSegments(emptyList(), 5_000L))
    }

    @Test
    fun `a cut film's own chapters are laid on its result by the import rule`() {
        // Seconds 6–10 first, then 2–6. One starts in no clip, so it lands on the next clip's
        // edge; Two is inside the second clip. Both marks sit on it, so the first plays untitled.
        val cut = listOf(TrimClip("a", 6_000L, 10_000L), TrimClip("b", 2_000L, 6_000L))
        val expected = listOf(EditedChapter(0L, 4_000L, ""), EditedChapter(4_000L, 6_000L, "One"), EditedChapter(6_000L, 8_000L, "Two"))
        assertEquals(expected, resultChapters(null, cut, header(own)))
    }

    @Test
    fun `an uncut film keeps its own table unless its recipe states a list`() {
        assertNull(resultChapters(null, emptyList(), header(own)))
        assertEquals(emptyList(), resultChapters(emptyList(), emptyList(), header(own)))
        val renamed = listOf(own[0].copy(title = "Intro"))
        assertEquals(listOf(EditedChapter(0L, 10_000L, "Intro")), resultChapters(renamed, emptyList(), header(own)))
    }
}
