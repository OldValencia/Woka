package com.woka.integration

import com.woka.core.data.SettingsRepositoryImpl
import com.woka.feature.editor.core.EditDocument
import com.woka.feature.editor.core.EditorToolRegistry
import com.woka.feature.editor.tools.trim.ChapterMark
import com.woka.feature.editor.tools.trim.TrimTool
import com.woka.feature.editor.tools.trim.WHOLE_SOURCE_ID
import com.woka.fixtures.BITMAP_SUBS
import com.woka.fixtures.SampleMedia
import com.woka.probe.readBack
import com.woka.support.MainDispatcherRule
import com.woka.support.cuts
import com.woka.support.render
import com.woka.support.withTempStorageRoot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.bytedeco.ffmpeg.avformat.AVStream
import org.bytedeco.ffmpeg.global.avformat.AV_DISPOSITION_DEFAULT
import org.bytedeco.ffmpeg.global.avutil.av_dict_get
import org.bytedeco.ffmpeg.global.avutil.av_get_media_type_string
import org.bytedeco.ffmpeg.global.avutil.av_rescale_q
import org.bytedeco.ffmpeg.global.avutil.av_make_q
import org.bytedeco.ffmpeg.global.avcodec.av_packet_unref
import org.bytedeco.ffmpeg.global.avcodec.avcodec_get_name
import org.bytedeco.javacv.FFmpegFrameGrabber
import org.junit.Rule
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A copied render keeps every track its container holds (R110-004, reported 2026-12-05): a 4K
 * film with nine dubs and four subtitle tracks failed with `-22`, because JavaCV's recorder
 * wrote every dub into its one audio stream. Each track now has its own, with its title,
 * language and default flag, and its packets move with the picture they belong to.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RenderTracksTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule(UnconfinedTestDispatcher())

    @Test
    fun `eight dubs and three subtitle tracks are copied, each as it was`() = onCopyOf(SampleMedia.episode(1, ".mkv")) { source, registry ->
        val marks = listOf(ChapterMark("a", WHOLE_SOURCE_ID, 0L, "One"), ChapterMark("b", WHOLE_SOURCE_ID, 1_000L, "Two"))
        val out = render(source, EditDocument(ops = listOf(TrimTool.opFor(emptyList(), marks))), registry)
        val tracks = tracksOf(out)
        assertEquals(tracksOf(source), tracks)
        assertEquals(8, tracks.count { it.startsWith("audio") })
        assertEquals(8, packetsPerStream(out).filterKeys { it in 1..8 }.values.count { it > 0 }, "a dub came out silent")
        assertTrue(readBack(out).firstDecodes)
    }

    @Test
    fun `a cut keeps both bitmap subtitle tracks, their events moved with the picture`() = onCopyOf(BITMAP_SUBS) { source, registry ->
        val out = render(source, cuts(10_000L to 20_000L, 30_000L to 40_000L), registry)
        assertEquals(tracksOf(source), tracksOf(out))
        assertEquals(listOf(2_000L, 9_000L, 12_000L, 19_000L), startsMs(out, stream = 2), "the VobSub events")
        // Each clip's second starts on a keyframe whose dts Matroska leaves out after a seek.
        assertEquals(100, packetsPerStream(out).getValue(0), "20 s of 5 fps picture")
        assertTrue(packetsPerStream(out).getValue(1) > 0, "the PGS track came out empty")
        assertTrue(readBack(out).firstDecodes)
    }

    /** [name] from the corpus, copied out first: a render lands beside its source. */
    private fun onCopyOf(name: String, block: (File, EditorToolRegistry) -> Unit) = withTempStorageRoot {
        val dir = Files.createTempDirectory("woka-tracks").toFile()
        try {
            val source = SampleMedia.file(name).copyTo(File(dir, name))
            block(source, EditorToolRegistry(listOf(TrimTool), SettingsRepositoryImpl()))
        } finally {
            dir.deleteRecursively()
        }
    }

    /** Each stream as `type codec language title default`. */
    private fun tracksOf(file: File): List<String> = open(file) { grabber ->
        val context = grabber.formatContext
        (0 until context.nb_streams()).map { index ->
            val stream = context.streams(index)
            val codec = stream.codecpar()
            val default = stream.disposition() and AV_DISPOSITION_DEFAULT != 0
            "${av_get_media_type_string(codec.codec_type()).string} ${avcodec_get_name(codec.codec_id()).string} " +
                "${tag(stream, "language")} ${tag(stream, "title")} $default"
        }
    }

    private fun packetsPerStream(file: File): Map<Int, Int> = open(file) { grabber ->
        val counts = HashMap<Int, Int>()
        while (true) {
            val packet = grabber.grabPacket() ?: break
            counts.merge(packet.stream_index(), 1, Int::plus)
            av_packet_unref(packet)
        }
        counts
    }

    /** The presentation time of each of [stream]'s packets, in ms. */
    private fun startsMs(file: File, stream: Int): List<Long> = open(file) { grabber ->
        val base = grabber.formatContext.streams(stream).time_base()
        val starts = ArrayList<Long>()
        while (true) {
            val packet = grabber.grabPacket() ?: break
            if (packet.stream_index() == stream) starts += av_rescale_q(packet.pts(), base, av_make_q(1, 1000))
            av_packet_unref(packet)
        }
        starts
    }

    private fun tag(stream: AVStream, key: String): String =
        av_dict_get(stream.metadata(), key, null, 0)?.value()?.getString("UTF-8") ?: "-"

    private fun <T> open(file: File, read: (FFmpegFrameGrabber) -> T): T {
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
