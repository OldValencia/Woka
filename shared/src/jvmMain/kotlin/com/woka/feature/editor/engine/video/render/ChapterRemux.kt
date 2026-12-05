package com.woka.feature.editor.engine.video.render

import com.woka.feature.editor.tools.trim.ChapterRange
import org.bytedeco.ffmpeg.avformat.AVChapter
import org.bytedeco.ffmpeg.avformat.AVFormatContext
import org.bytedeco.ffmpeg.avformat.AVIOContext
import org.bytedeco.ffmpeg.avformat.AVIOInterruptCB
import org.bytedeco.ffmpeg.avformat.AVInputFormat
import org.bytedeco.ffmpeg.avformat.AVOutputFormat
import org.bytedeco.ffmpeg.avcodec.AVCodec
import org.bytedeco.ffmpeg.avutil.AVDictionary
import org.bytedeco.ffmpeg.avutil.AVRational
import org.bytedeco.ffmpeg.global.avcodec.av_packet_alloc
import org.bytedeco.ffmpeg.global.avcodec.av_packet_free
import org.bytedeco.ffmpeg.global.avcodec.av_packet_rescale_ts
import org.bytedeco.ffmpeg.global.avcodec.avcodec_parameters_copy
import org.bytedeco.ffmpeg.global.avformat.AVIO_FLAG_WRITE
import org.bytedeco.ffmpeg.global.avformat.av_interleaved_write_frame
import org.bytedeco.ffmpeg.global.avformat.av_read_frame
import org.bytedeco.ffmpeg.global.avformat.av_write_trailer
import org.bytedeco.ffmpeg.global.avformat.avformat_alloc_output_context2
import org.bytedeco.ffmpeg.global.avformat.avformat_close_input
import org.bytedeco.ffmpeg.global.avformat.avformat_find_stream_info
import org.bytedeco.ffmpeg.global.avformat.avformat_free_context
import org.bytedeco.ffmpeg.global.avformat.avformat_new_stream
import org.bytedeco.ffmpeg.global.avformat.avformat_open_input
import org.bytedeco.ffmpeg.global.avformat.avformat_write_header
import org.bytedeco.ffmpeg.global.avformat.avio_closep
import org.bytedeco.ffmpeg.global.avformat.avio_open2
import org.bytedeco.ffmpeg.global.avutil.av_dict_copy
import org.bytedeco.ffmpeg.global.avutil.av_dict_free
import org.bytedeco.ffmpeg.global.avutil.av_dict_set
import org.bytedeco.ffmpeg.global.avutil.av_mallocz
import org.bytedeco.javacpp.BytePointer
import org.bytedeco.javacpp.Loader
import org.bytedeco.javacpp.Pointer
import org.bytedeco.javacpp.PointerPointer
import java.io.File

/**
 * The second pass a render with chapters takes (R110-004, `writeChapters`): FFmpeg's own API,
 * because the recorder's context is out of reach. Split out of `RenderChapters` for the size
 * mandate.
 */

/** [from] into [to], packet for packet, with [chapters]; false when [alive] stopped it. */
internal fun remux(from: File, to: File, format: String, chapters: List<ChapterRange>, unofficial: Boolean, alive: () -> Boolean): Boolean {
    val input = AVFormatContext(null)
    check(avformat_open_input(input, from.path, null as AVInputFormat?, null as AVDictionary?) >= 0) { "the render could not be read back" }
    var output: AVFormatContext? = null
    try {
        check(avformat_find_stream_info(input, null as PointerPointer<*>?) >= 0) { "the render's streams could not be read" }
        val out = AVFormatContext(null)
        check(avformat_alloc_output_context2(out, null as AVOutputFormat?, format, to.path) >= 0) { "no $format muxer" }
        output = out
        for (index in 0 until input.nb_streams()) {
            val source = input.streams(index)
            val stream = avformat_new_stream(out, null as AVCodec?)
            check(avcodec_parameters_copy(stream.codecpar(), source.codecpar()) >= 0) { "a stream could not be copied" }
            stream.time_base(source.time_base())
            stream.disposition(source.disposition())
            stream.metadata(copied(source.metadata()))
        }
        out.metadata(copied(input.metadata()))
        attach(out, chapters)
        val io = AVIOContext(null)
        check(avio_open2(io, to.path, AVIO_FLAG_WRITE, null as AVIOInterruptCB?, null as AVDictionary?) >= 0) { "the chapters could not be written" }
        out.pb(io)
        val options = AVDictionary(null)
        if (unofficial) av_dict_set(options, "strict", "unofficial", 0)
        val header = avformat_write_header(out, options)
        av_dict_free(options)
        check(header >= 0) { "the chapters could not be written" }
        val packet = av_packet_alloc()
        try {
            while (alive() && av_read_frame(input, packet) >= 0) {
                val at = packet.stream_index()
                av_packet_rescale_ts(packet, input.streams(at).time_base(), out.streams(at).time_base())
                packet.pos(-1L)
                check(av_interleaved_write_frame(out, packet) >= 0) { "a packet could not be written" }
            }
        } finally {
            av_packet_free(packet)
        }
        if (!alive()) return false
        check(av_write_trailer(out) >= 0) { "the chapters could not be written" }
        return true
    } finally {
        output?.let { out ->
            out.pb()?.let { avio_closep(it) }
            avformat_free_context(out)
        }
        avformat_close_input(input)
    }
}

/**
 * [chapters] as the context's own, every one allocated by FFmpeg so `avformat_free_context`
 * frees it: milliseconds, and a title only where there is one — an untitled chapter has none.
 */
private fun attach(context: AVFormatContext, chapters: List<ChapterRange>) {
    val array = PointerPointer<AVChapter>(av_mallocz(chapters.size.toLong() * Loader.sizeof(Pointer::class.java)))
    context.chapters(array)
    chapters.forEachIndexed { index, range ->
        val chapter = AVChapter(av_mallocz(Loader.sizeof(AVChapter::class.java).toLong()))
        chapter.id(index.toLong())
        chapter.time_base(AVRational().num(1).den(1000))
        chapter.start(range.startMs)
        chapter.end(range.endMs)
        val metadata = AVDictionary(null)
        if (range.title.isNotEmpty()) av_dict_set(metadata, BytePointer("title"), BytePointer(range.title, "UTF-8"), 0)
        chapter.metadata(metadata)
        context.chapters(index, chapter)
        context.nb_chapters(index + 1)
    }
}

/** A copy of [from], for a new context to own. */
private fun copied(from: AVDictionary?): AVDictionary {
    val copy = AVDictionary(null)
    if (from != null) av_dict_copy(copy, from, 0)
    return copy
}
