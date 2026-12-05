package com.woka.feature.editor.engine.video.render

import org.bytedeco.ffmpeg.avcodec.AVPacket
import org.bytedeco.ffmpeg.avutil.AVRational
import org.bytedeco.ffmpeg.global.avcodec.AV_PKT_FLAG_KEY
import org.bytedeco.ffmpeg.global.avcodec.av_packet_unref
import org.bytedeco.ffmpeg.global.avformat.AVSEEK_FLAG_BACKWARD
import org.bytedeco.ffmpeg.global.avformat.av_seek_frame
import org.bytedeco.ffmpeg.global.avutil.AVMEDIA_TYPE_SUBTITLE
import org.bytedeco.ffmpeg.global.avutil.AVMEDIA_TYPE_VIDEO
import org.bytedeco.ffmpeg.global.avutil.AV_NOPTS_VALUE
import org.bytedeco.ffmpeg.global.avutil.av_make_q
import org.bytedeco.ffmpeg.global.avutil.av_rescale_q
import org.bytedeco.javacv.FFmpegFrameGrabber

/** `AV_TIME_BASE_Q`, which the presets do not expose as a value. */
private val MICROS: AVRational = av_make_q(1, 1_000_000)

/**
 * The output side of a copy (ME-291): its muxer, where the next segment's first
 * keyframe is to be presented, and the last dts written per input stream — a packet that
 * would go backwards is dropped rather than refused by the muxer. It never fired in the
 * probe, and it is kept because a refused packet is a failed render. [nextDts] is where
 * each stream's next packet is due, for one that comes without a dts.
 */
internal class PacketSink(val muxer: CopyMuxer) {
    val lastDts = HashMap<Int, Long>()
    val nextDts = HashMap<Int, Long>()
    var nextUs = 0L
}

/**
 * Copies source `[fromUs, untilUs)` into [sink], rebased so it starts where the previous
 * segment ended — **ME-290's measured recipe, moved from the probe unchanged**:
 *
 * - the seek is `av_seek_frame` on the grabber's own context, never `setTimestamp`, which
 *   decodes forward and would eat packets;
 * - copying starts at the first video keyframe after it, and audio stamped before it is
 *   dropped — which is why a copy is only offered when every clip starts on one;
 * - one shift per segment, anchored on that keyframe's **pts**: anchoring on dts left an
 *   HEVC clip with B-frames starting 133 ms late.
 *
 * [onPacket] gets each written packet's source time in µs, for the progress bar. [alive]
 * is asked per packet, so a cancel lands within one packet.
 */
internal fun copySpan(
    grabber: FFmpegFrameGrabber,
    sink: PacketSink,
    fromUs: Long,
    untilUs: Long,
    alive: () -> Boolean,
    onPacket: (Long) -> Unit
) {
    val context = grabber.formatContext
    val start = containerStartUs(grabber)
    // **Not on a fresh grabber at 0**, which is where it already is: measured 2026-11-01, a
    // Dahua `.dav` — no index, its start a wall-clock epoch — copied nothing at all after a
    // seek to its own start. A grabber that has already been read has to go back, though.
    if (fromUs > 0L || sink.nextUs > 0L) av_seek_frame(context, -1, fromUs + start, AVSEEK_FLAG_BACKWARD)
    var shiftUs: Long? = null
    grabber.eachPacket(alive) { packet ->
        val index = packet.stream_index()
        if (!sink.muxer.takes(index)) return@eachPacket true
        val base = context.streams(index).time_base()
        // The film's picture anchors and ends a span; every other track rides along on its shift.
        val video = index == sink.muxer.video
        val atUs = av_rescale_q(stampOf(packet), base, MICROS)
        if (shiftUs == null) {
            if (!video || packet.flags() and AV_PKT_FLAG_KEY == 0) return@eachPacket true
            // `AVSEEK_FLAG_BACKWARD` lands on the keyframe at or *before* the cut, and the copy
            // is allowed for one up to 16 ms after it — so the GOP the user cut away was copied
            // in front of the clip (1.0.6 review). The span starts on the keyframe at the cut.
            if (atUs < fromUs + start) return@eachPacket true
            shiftUs = atUs - sink.nextUs
        }
        if (atUs >= untilUs + start) return@eachPacket !video
        // A subtitle line still up at the cut ends with it, not over the next clip (2026-12-05).
        if (context.streams(index).codecpar().codec_type() == AVMEDIA_TYPE_SUBTITLE) {
            packet.duration(minOf(packet.duration(), av_rescale_q(untilUs + start, MICROS, base) - stampOf(packet)))
        }
        val shift = av_rescale_q(shiftUs, MICROS, base)
        if (packet.pts() != AV_NOPTS_VALUE) packet.pts(packet.pts() - shift)
        if (packet.dts() != AV_NOPTS_VALUE) packet.dts(packet.dts() - shift)
        val last = sink.lastDts[index]
        // Matroska gives a B-frame keyframe no dts after a seek, which the muxer refuses mid-file (-22,
        // 2026-12-05): it goes where the stream's next packet was due, as ffmpeg's copy puts it.
        if (packet.dts() == AV_NOPTS_VALUE && last != null) {
            packet.dts(minOf(stampOf(packet), maxOf(last + 1L, sink.nextDts.getValue(index))))
        }
        // The first packet without one is the muxer's to place.
        val dts = packet.dts()
        if (last != null && (dts < last || dts == last && !sink.muxer.takesEqualDts(index))) return@eachPacket true
        if (dts != AV_NOPTS_VALUE) {
            sink.lastDts[index] = dts
            sink.nextDts[index] = dts + packet.duration()
        }
        if (video) {
            val endUs = av_rescale_q(stampOf(packet) + packet.duration(), base, MICROS)
            sink.nextUs = maxOf(sink.nextUs, endUs)
        }
        sink.muxer.write(packet)
        onPacket(atUs - start)
        true
    }
}

/**
 * Every video keyframe's presentation time, in ms from the container's start — read off
 * packet flags with nothing decoded, 2–4 ms for a short file (ME-290). The grabber is left
 * at the end; whoever copies seeks first anyway.
 */
internal fun keyframesMs(grabber: FFmpegFrameGrabber, alive: () -> Boolean = { true }): List<Long> {
    val context = grabber.formatContext
    val start = containerStartUs(grabber)
    val keys = ArrayList<Long>()
    // Asked per packet: on a multi-GB film this walk is seconds, and ✕ waited it out (1.0.6 review).
    grabber.eachPacket(alive) { packet ->
        val stream = context.streams(packet.stream_index())
        val key = stream.codecpar().codec_type() == AVMEDIA_TYPE_VIDEO && packet.flags() and AV_PKT_FLAG_KEY != 0
        if (key) keys += (av_rescale_q(stampOf(packet), stream.time_base(), MICROS) - start) / 1000L
        true
    }
    return keys
}

/**
 * Each packet the grabber reads, while [alive] and until [read] answers false — **let go once
 * read**. JavaCV's `grabPacket` only calls `av_read_frame`: the packet's buffer is the caller's
 * to unreference, and the keyframe walk that never did kept the whole film in memory — 8.7 GB
 * for a 7 GB 4K film, past JavaCPP's ceiling, so its export failed (reported 2026-12-05). A
 * packet the muxer wrote is already blank, and unreferencing a blank one does nothing.
 */
private inline fun FFmpegFrameGrabber.eachPacket(alive: () -> Boolean, read: (AVPacket) -> Boolean) {
    while (alive()) {
        val packet = grabPacket() ?: return
        val more = try {
            read(packet)
        } finally {
            av_packet_unref(packet)
        }
        if (!more) return
    }
}

/** The container's own start time in µs; `AV_NOPTS_VALUE` reads as zero. */
internal fun containerStartUs(grabber: FFmpegFrameGrabber): Long =
    grabber.formatContext.start_time().takeIf { it != AV_NOPTS_VALUE } ?: 0L

private fun stampOf(packet: AVPacket): Long =
    if (packet.pts() != AV_NOPTS_VALUE) packet.pts() else packet.dts()
