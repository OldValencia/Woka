package com.woka.feature.editor.engine.video.render

import org.bytedeco.javacv.FFmpegFrameFilter
import org.bytedeco.javacv.FFmpegFrameRecorder
import org.bytedeco.javacv.Frame
import java.nio.ShortBuffer

/**
 * An encode's sound, kept level with its picture clip by clip (1.0.6 review).
 *
 * The picture is placed by timestamp and the sound appended by sample count, so anything a
 * clip's sound came up short by — its tail lost when the video passed the cut first (a muxer
 * interleaves up to a second), the `atempo` buffer dropped when the filter was stopped, a
 * source whose sound starts after its picture — moved every later clip's sound earlier, and a
 * film with many cuts drifted out of sync. So the sound is **counted**: each clip's is cut to
 * the sample at its range, the tempo filter is drained at the end, and silence makes up any
 * shortfall before the clip's first sound and after its last.
 *
 * Interleaved 16-bit throughout — what the render's grabber is asked for.
 */
internal class RenderAudio(
    private val recorder: FFmpegFrameRecorder,
    private val sampleRate: Int,
    private val channels: Int
) {
    /** Sample frames written so far. */
    private var written = 0L

    val present: Boolean get() = sampleRate > 0 && channels > 0

    /** Silence up to [outUs] on the output, when the sound so far falls short of it. */
    fun padTo(outUs: Long) {
        if (!present) return
        var short = outUs * sampleRate / 1_000_000L - written
        while (short > 0) {
            val count = minOf(short, sampleRate.toLong()).toInt()
            write(ShortArray(count * channels))
            short -= count
        }
    }

    /**
     * [frame]'s samples between source [fromUs] and [untilUs], given the frame starts at
     * [atUs] — cut to the sample, as the preview's splice does. Null when none fall inside.
     */
    fun within(frame: Frame, atUs: Long, fromUs: Long, untilUs: Long): Frame? {
        val pcm = frame.samples?.firstOrNull() as? ShortBuffer ?: return null
        val frames = pcm.remaining() / channels
        val keepFrom = frameAt(fromUs - atUs).coerceIn(0, frames)
        val keepTo = frameAt(untilUs - atUs).coerceIn(keepFrom, frames)
        if (keepTo == keepFrom) return null
        if (keepFrom == 0 && keepTo == frames) return frame
        val kept = ShortArray((keepTo - keepFrom) * channels)
        pcm.position(pcm.position() + keepFrom * channels)
        pcm.get(kept)
        frame.samples = arrayOf(ShortBuffer.wrap(kept))
        return frame
    }

    /** [samples] through [tempo] into the output, counted. */
    fun record(tempo: FFmpegFrameFilter?, samples: Frame) {
        if (tempo == null) return count(samples)
        tempo.push(samples)
        while (true) count(tempo.pullSamples() ?: break)
    }

    /** What [tempo] still holds at the clip's end, then the filter closed. */
    fun drain(tempo: FFmpegFrameFilter?) {
        tempo ?: return
        runCatching {
            tempo.push(null)
            while (true) count(tempo.pullSamples() ?: break)
        }
        runCatching {
            tempo.stop()
            tempo.release()
        }
    }

    /** What a decoded block is copied into before the recorder sees it; grown, never shrunk. */
    private var copy = ShortArray(0)

    /**
     * [samples] into the output, **as a copy the recorder can keep** (F5).
     *
     * JavaCV's recorder keeps a pointer to the last buffer it was given, and writes the next
     * array-backed one into it when it fits. Given a grabber's or filter's direct buffer, that
     * pointer is the other's memory — which the grabber frees on its next sound frame — and the
     * silence [padTo] writes next went into it. A freed block taken over by the decoder got
     * zeros where a function pointer was: the native crash in `av_refstruct_*` that took the test
     * JVM down 3 times in 11 runs (measured 2026-12-05). Only array-backed buffers reach the
     * recorder, so the pointer it keeps is to a copy of its own.
     */
    private fun count(samples: Frame) {
        val pcm = samples.samples?.firstOrNull() as? ShortBuffer ?: return recorder.record(samples)
        val size = pcm.remaining()
        written += size / channels.coerceAtLeast(1)
        if (copy.size < size) copy = ShortArray(size)
        pcm.duplicate().get(copy, 0, size)
        recorder.recordSamples(sampleRate, channels, ShortBuffer.wrap(copy, 0, size))
    }

    private fun write(silence: ShortArray) {
        written += silence.size / channels
        recorder.recordSamples(sampleRate, channels, ShortBuffer.wrap(silence))
    }

    private fun frameAt(us: Long): Int = (us * sampleRate / 1_000_000L).toInt()
}
