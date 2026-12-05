package com.woka.feature.editor.engine.video.render

import com.woka.feature.editor.tools.trim.ChapterRange
import org.bytedeco.ffmpeg.avcodec.AVCodec
import org.bytedeco.ffmpeg.avcodec.AVPacket
import org.bytedeco.ffmpeg.avformat.AVFormatContext
import org.bytedeco.ffmpeg.avformat.AVIOContext
import org.bytedeco.ffmpeg.avformat.AVIOInterruptCB
import org.bytedeco.ffmpeg.avformat.AVOutputFormat
import org.bytedeco.ffmpeg.avformat.AVStream
import org.bytedeco.ffmpeg.avutil.AVDictionary
import org.bytedeco.ffmpeg.global.avcodec.FF_COMPLIANCE_NORMAL
import org.bytedeco.ffmpeg.global.avcodec.FF_COMPLIANCE_UNOFFICIAL
import org.bytedeco.ffmpeg.global.avcodec.av_packet_rescale_ts
import org.bytedeco.ffmpeg.global.avcodec.avcodec_parameters_copy
import org.bytedeco.ffmpeg.global.avformat.AVFMT_TS_NONSTRICT
import org.bytedeco.ffmpeg.global.avformat.AVIO_FLAG_WRITE
import org.bytedeco.ffmpeg.global.avformat.AV_DISPOSITION_ATTACHED_PIC
import org.bytedeco.ffmpeg.global.avformat.av_interleaved_write_frame
import org.bytedeco.ffmpeg.global.avformat.av_write_trailer
import org.bytedeco.ffmpeg.global.avformat.avformat_alloc_output_context2
import org.bytedeco.ffmpeg.global.avformat.avformat_free_context
import org.bytedeco.ffmpeg.global.avformat.avformat_new_stream
import org.bytedeco.ffmpeg.global.avformat.avformat_query_codec
import org.bytedeco.ffmpeg.global.avformat.avformat_write_header
import org.bytedeco.ffmpeg.global.avformat.avio_closep
import org.bytedeco.ffmpeg.global.avformat.avio_open2
import org.bytedeco.ffmpeg.global.avutil.AVMEDIA_TYPE_ATTACHMENT
import org.bytedeco.ffmpeg.global.avutil.AVMEDIA_TYPE_AUDIO
import org.bytedeco.ffmpeg.global.avutil.AVMEDIA_TYPE_SUBTITLE
import org.bytedeco.ffmpeg.global.avutil.AVMEDIA_TYPE_VIDEO
import org.bytedeco.ffmpeg.global.avutil.av_dict_free
import org.bytedeco.ffmpeg.global.avutil.av_dict_set
import org.bytedeco.ffmpeg.global.avutil.av_strerror
import java.io.File

/**
 * A stream copy's output (ME-291; R110-004, 2026-12-05): FFmpeg's own muxer, **every stream
 * the target holds in a stream of its own** — the picture, each sound and subtitle track with its
 * title, language and default flag, and a Matroska file's attachments, its subtitles' fonts.
 *
 * Not `FFmpegFrameRecorder`, which has one audio stream and writes every sound packet into it:
 * a film with nine dubs failed with `-22`, the muxer seeing that stream's time go backwards.
 * A stream the target cannot hold — SubRip in MP4, a subtitle in AVI — is left out rather than
 * failing the render; a second picture or an MP4's cover is too. [chapters] go in before the
 * header, so a copy needs no second pass for them. [unofficial] is `strict unofficial`, which
 * a Dolby Vision profile 5 stream needs (DV5-102); [retag] clears the source container's codec
 * tags, which another container's muxer refuses (1.0.6 review).
 */
internal class CopyMuxer(
    private val input: AVFormatContext,
    target: File,
    format: String,
    retag: Boolean,
    chapters: List<ChapterRange>,
    unofficial: Boolean
) : AutoCloseable {

    /** The input stream a copy is anchored on: the film's picture. */
    val video: Int = (0 until input.nb_streams()).firstOrNull { isPicture(input.streams(it)) }
        ?: error("the film has no picture to copy")

    private val out = AVFormatContext(null)
    private val outputOf = IntArray(input.nb_streams()) { -1 }

    init {
        try {
            check(avformat_alloc_output_context2(out, null as AVOutputFormat?, format, target.path) >= 0) { "no $format muxer" }
            val compliance = if (unofficial) FF_COMPLIANCE_UNOFFICIAL else FF_COMPLIANCE_NORMAL
            for (index in 0 until input.nb_streams()) {
                val source = input.streams(index)
                if (index != video && !holds(source, format, compliance)) continue
                val stream = avformat_new_stream(out, null as AVCodec?)
                check(avcodec_parameters_copy(stream.codecpar(), source.codecpar()) >= 0) { "a stream could not be copied" }
                if (retag) stream.codecpar().codec_tag(0)
                stream.time_base(source.time_base())
                stream.disposition(source.disposition())
                stream.metadata(ownTags(source.metadata()))
                outputOf[index] = stream.index()
            }
            out.metadata(ownTags(input.metadata()))
            attach(out, chapters)
            val io = AVIOContext(null)
            check(avio_open2(io, target.path, AVIO_FLAG_WRITE, null as AVIOInterruptCB?, null as AVDictionary?) >= 0) { "${target.name} could not be written" }
            out.pb(io)
            val options = AVDictionary(null)
            if (unofficial) av_dict_set(options, "strict", "unofficial", 0)
            val header = avformat_write_header(out, options)
            av_dict_free(options)
            check(header >= 0) { "the $format header could not be written: ${errorText(header)}" }
        } catch (failure: Throwable) {
            close()
            throw failure
        }
    }

    private val nonStrict = out.oformat().flags() and AVFMT_TS_NONSTRICT != 0

    /**
     * Whether the muxer takes two packets of input stream [index] at one dts: any subtitle
     * track's, where a sign and a line start together, and in Matroska any; MP4 refuses the rest.
     */
    fun takesEqualDts(index: Int): Boolean = nonStrict || input.streams(index).codecpar().codec_type() == AVMEDIA_TYPE_SUBTITLE

    /** Whether packets of input stream [index] are written; a stream that appeared after the header is not. */
    fun takes(index: Int): Boolean = index < outputOf.size && outputOf[index] >= 0

    /** [packet], already rebased in its input stream's time base, into its own output stream. */
    fun write(packet: AVPacket) {
        val from = packet.stream_index()
        val to = outputOf[from]
        av_packet_rescale_ts(packet, input.streams(from).time_base(), out.streams(to).time_base())
        packet.stream_index(to)
        packet.pos(-1L)
        val written = av_interleaved_write_frame(out, packet)
        check(written >= 0) { "a packet of stream $from could not be written: ${errorText(written)}" }
    }

    /** The packets still held for interleaving, and the index. */
    fun finish() {
        val written = av_write_trailer(out)
        check(written >= 0) { "the file could not be finished: ${errorText(written)}" }
    }

    override fun close() {
        out.pb()?.let { avio_closep(it) }
        avformat_free_context(out)
    }

    /** A track the target container holds, as FFmpeg's muxer answers; attachments only Matroska keeps. */
    private fun holds(stream: AVStream, format: String, compliance: Int): Boolean {
        val codec = stream.codecpar()
        return when (codec.codec_type()) {
            AVMEDIA_TYPE_AUDIO, AVMEDIA_TYPE_SUBTITLE -> avformat_query_codec(out.oformat(), codec.codec_id(), compliance) > 0
            AVMEDIA_TYPE_ATTACHMENT -> format == "matroska"
            else -> false
        }
    }
}

/** A video stream that moves — not a cover, which is a picture stream holding one still. */
private fun isPicture(stream: AVStream): Boolean =
    stream.codecpar().codec_type() == AVMEDIA_TYPE_VIDEO && stream.disposition() and AV_DISPOSITION_ATTACHED_PIC == 0

/** FFmpeg's words for an error [code]. */
private fun errorText(code: Int): String {
    val text = ByteArray(128)
    av_strerror(code, text, text.size.toLong())
    return "${String(text, 0, text.indexOf(0).takeIf { it >= 0 } ?: text.size)} ($code)"
}
