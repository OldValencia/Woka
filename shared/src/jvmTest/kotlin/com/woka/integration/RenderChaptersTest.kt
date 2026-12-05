package com.woka.integration

import com.woka.feature.editor.core.EditDocument
import com.woka.feature.editor.core.EditSaveResult
import com.woka.feature.editor.core.EditorToolRegistry
import com.woka.feature.editor.core.ToolOp
import com.woka.feature.editor.engine.video.render.RenderChoices
import com.woka.feature.editor.engine.video.render.renderVideo
import com.woka.feature.editor.tools.trim.ChapterMark
import com.woka.feature.editor.tools.trim.TrimClip
import com.woka.feature.editor.tools.trim.TrimTool
import com.woka.feature.editor.tools.trim.WHOLE_SOURCE_ID
import com.woka.feature.viewer.video.engine.probe.probeChapterMarks
import com.woka.probe.generateClip
import com.woka.probe.readBack
import com.woka.support.MainDispatcherRule
import com.woka.support.RENDER_SIZE
import com.woka.support.onClip
import com.woka.support.render
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.bytedeco.ffmpeg.global.avutil.AVMEDIA_TYPE_VIDEO
import org.bytedeco.javacv.FFmpegFrameGrabber
import org.junit.Rule
import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * `Render video…` writes the edited chapters (R110-004): result-time starts and titles, two
 * chapters with one title and an untitled one included, on the copy path and the encode path.
 * Read back by FFmpeg itself, as `ffprobe -show_chapters` reads them.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RenderChaptersTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule(UnconfinedTestDispatcher())

    private val marks = listOf(
        ChapterMark("a", WHOLE_SOURCE_ID, 0L, "Part"),
        ChapterMark("b", WHOLE_SOURCE_ID, 1_000L, "Part"),
        ChapterMark("c", WHOLE_SOURCE_ID, 2_500L)
    )

    @Test
    fun `a chapter-only change is copied, packet for packet, with its chapters`() = onClip { source, registry ->
        val out = render(source, EditDocument(ops = listOf(TrimTool.opFor(emptyList(), marks))), registry)
        assertEquals(listOf(0L to "Part", 1_000L to "Part", 2_500L to ""), chaptersOf(out))
        assertContentEquals(firstVideoPacket(source), firstVideoPacket(out), "the picture was encoded, not copied")
        assertTrue(readBack(out).firstDecodes)
        assertTrue(out.parentFile.listFiles()!!.none { it.name.contains(".woka-render") }, "scratch left behind")
    }

    @Test
    fun `an encode carries the chapters too`() = onClip { source, registry ->
        val tinted = EditDocument(ops = listOf(ToolOp("tint"), TrimTool.opFor(emptyList(), marks)))
        val out = render(source, tinted, registry)
        assertEquals(listOf(0L to "Part", 1_000L to "Part", 2_500L to ""), chaptersOf(out))
        assertTrue(readBack(out).firstDecodes)
    }

    @Test
    fun `a cut Matroska film carries its chapters on the result`() = onMkv { source, registry ->
        val clips = listOf(TrimClip("c0", 0L, 1_000L), TrimClip("c1", 2_000L, 3_000L))
        val onClips = listOf(ChapterMark("one", "c0", 0L, "One"), ChapterMark("two", "c1", 2_500L, "Two"))
        val out = render(source, EditDocument(ops = listOf(TrimTool.opFor(clips, onClips))), registry)
        assertEquals("mkv", out.extension)
        assertEquals(listOf(0L to "One", 1_500L to "Two"), chaptersOf(out))
        assertTrue(abs(readBack(out).durationMs - 2_000L) <= 100L)
    }

    /** An AVI copies into the container its export picked: MKV and MP4 keep the chapters, AVI cannot. */
    @Test
    fun `an AVI with chapters copies into the picked container`() = onAvi { source, registry ->
        val document = EditDocument(ops = listOf(TrimTool.opFor(emptyList(), marks)))
        val picked = listOf("mkv", "mp4", "avi").associateWith { container ->
            val result = renderVideo(source, document, { emptyList() }, registry, RENDER_SIZE, { true }, {}, RenderChoices(container = container))
            File(assertIs<EditSaveResult.Saved>(result, "the $container render failed: $result").path)
        }
        picked.forEach { (container, out) -> assertEquals(container, out.extension) }
        assertEquals(listOf(0L to "Part", 1_000L to "Part", 2_500L to ""), chaptersOf(picked.getValue("mkv")))
        assertEquals(listOf(0L to "Part", 1_000L to "Part", 2_500L to ""), chaptersOf(picked.getValue("mp4")))
        assertEquals(emptyList(), chaptersOf(picked.getValue("avi")))
        picked.values.forEach { assertTrue(readBack(it).firstDecodes, "${it.name} does not decode") }
    }

    /** `onClip`'s film, as Matroska. */
    private fun onMkv(block: (File, EditorToolRegistry) -> Unit) = onClip { mp4, registry ->
        val mkv = File(mp4.parentFile, "clip.mkv")
        generateClip(mkv, "libopenh264", seconds = 4, gop = 15, format = "matroska")
        block(mkv, registry)
    }

    /** `onClip`'s film, as AVI. */
    private fun onAvi(block: (File, EditorToolRegistry) -> Unit) = onClip { mp4, registry ->
        val avi = File(mp4.parentFile, "clip.avi")
        generateClip(avi, "libopenh264", seconds = 4, gop = 15, format = "avi")
        block(avi, registry)
    }

    /** Each chapter's start, to 20 ms, and title, as the file states them. */
    private fun chaptersOf(file: File): List<Pair<Long, String>> = grab(file) { grabber ->
        probeChapterMarks(grabber, grabber.lengthInTime / 1000L).map { (it.sourceMs + 10L) / 20L * 20L to it.title }
    }

    private fun firstVideoPacket(file: File): ByteArray = grab(file) { grabber ->
        generateSequence { grabber.grabPacket() }
            .first { grabber.formatContext.streams(it.stream_index()).codecpar().codec_type() == AVMEDIA_TYPE_VIDEO }
            .let { packet -> ByteArray(packet.size()).also { packet.data().get(it) } }
    }

    private fun <T> grab(file: File, read: (FFmpegFrameGrabber) -> T): T {
        val grabber = FFmpegFrameGrabber(file)
        grabber.start()
        try {
            return read(grabber)
        } finally {
            grabber.stop()
            grabber.release()
        }
    }
}
