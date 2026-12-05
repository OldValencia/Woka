package com.woka.integration

import com.woka.feature.editor.engine.video.render.writeChapters
import com.woka.feature.editor.tools.trim.ChapterMark
import com.woka.feature.editor.tools.trim.ChapterRange
import com.woka.feature.editor.tools.trim.WHOLE_SOURCE_ID
import com.woka.feature.viewer.video.engine.probe.probeChapterMarks
import com.woka.feature.viewer.video.engine.probe.probeChapters
import com.woka.fixtures.CHAPTERS
import com.woka.fixtures.NO_AUDIO
import com.woka.fixtures.SampleMedia
import com.woka.feature.viewer.video.model.MediaChapter
import com.woka.probe.generateClip
import com.woka.support.onGrabber
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private fun chaptersOf(name: String): List<MediaChapter> =
    onGrabber(SampleMedia.file(name)) { probeChapters(it, it.lengthInTime / 1000L) }

class MediaChapterProbeTest {

    @Test
    fun `chapters come back with the boundaries the container declares`() {
        val chapters = chaptersOf(CHAPTERS)
        assertEquals(3, chapters.size, chapters.toString())
        assertEquals(0L, chapters[0].startMs)
        assertEquals(800L, chapters[0].endMs)
        assertEquals(800L, chapters[1].startMs)
        assertEquals(2000L, chapters[1].endMs)
        assertEquals(2000L, chapters[2].startMs)
        assertEquals(3000L, chapters[2].endMs)
    }

    @Test
    fun `chapter boundaries never overlap or run backwards`() {
        val chapters = chaptersOf(CHAPTERS)
        chapters.forEach { assertTrue(it.endMs > it.startMs, "$it is empty or inverted") }
        chapters.zipWithNext { a, b -> assertTrue(b.startMs >= a.endMs, "$a overlaps $b") }
    }

    @Test
    fun `every chapter has a title, invented if the container gave none`() {
        chaptersOf(CHAPTERS).forEach { assertTrue(it.title.isNotBlank()) }
    }

    @Test
    fun `chapters sit inside the file's duration`() {
        val duration = onGrabber(SampleMedia.file(CHAPTERS)) { it.lengthInTime / 1000L }
        chaptersOf(CHAPTERS).forEach {
            assertTrue(it.startMs >= 0L && it.endMs <= duration, "$it runs outside 0..$duration")
        }
    }

    /** R110-004: the editor takes every chapter as the file stores it — no floor, no invented title. */
    @Test
    fun `the editor's marks are every chapter as stored, one included`() {
        val (marks, _) = marksAfterWriting(listOf(ChapterRange(0L, 4_000L, "Only", null)))
        assertEquals(listOf(ChapterMark("embedded-0", WHOLE_SOURCE_ID, 0L, "Only")), marks)
    }

    @Test
    fun `repeated and empty titles come back as they are, in order, the same on every read`() {
        val ranges = listOf(ChapterRange(0L, 1_000L, "Part", null), ChapterRange(1_000L, 2_500L, "Part", null), ChapterRange(2_500L, 4_000L, "", null))
        val (marks, again) = marksAfterWriting(ranges)
        assertEquals(listOf("embedded-0", "embedded-1", "embedded-2"), marks.map { it.id })
        assertEquals(listOf(0L to "Part", 1_000L to "Part", 2_500L to ""), marks.map { it.sourceMs to it.title })
        assertEquals(marks, again, "a second read must give equal marks")
    }

    /** A generated 4 s film given [ranges] by the render's own writer, its marks read twice. */
    private fun marksAfterWriting(ranges: List<ChapterRange>): Pair<List<ChapterMark>, List<ChapterMark>> {
        val dir = Files.createTempDirectory("woka-chapters").toFile()
        try {
            val mp4 = File(dir, "clip.mp4")
            generateClip(mp4, "libopenh264", seconds = 4, gop = 15)
            writeChapters(mp4, "mp4", ranges, unofficial = false) { true }
            val read = { onGrabber(mp4) { probeChapterMarks(it, it.lengthInTime / 1000L) } }
            return read() to read()
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `a file without chapters gives an empty list, not an exception`() {
        assertTrue(chaptersOf(SampleMedia.episode(2, ".mkv")).isEmpty())
        assertTrue(chaptersOf(NO_AUDIO).isEmpty())
    }
}
