package com.woka.feature.editor.save

import androidx.compose.ui.unit.IntSize
import org.bytedeco.ffmpeg.global.avutil.AV_PIX_FMT_PAL8
import org.bytedeco.ffmpeg.global.avutil.AV_PIX_FMT_RGB32
import org.bytedeco.ffmpeg.global.avutil.AV_PIX_FMT_RGBA
import org.bytedeco.javacv.FFmpegFrameFilter
import org.bytedeco.javacv.FFmpegFrameRecorder
import org.jetbrains.skia.Image
import java.io.File

/**
 * A palette per frame, chosen from that frame's own colours, transparency kept: what most
 * GIFs already carry, and a chain that answers one frame per frame — nothing waits for
 * the whole animation, so memory stays at one frame however long the GIF is. For an edited
 * GIF's copy (R110-001), whose frames are the source's own.
 */
private const val PER_FRAME_CHAIN =
    "split[a][b];[a]palettegen=stats_mode=single:reserve_transparent=1[p];[b][p]paletteuse=new=1:alpha_threshold=128"

/**
 * A video's frames mapped onto one shared palette (ME-296 rework). Error diffusion: of the
 * three dithers it alone left neither a grid (ordered) nor blotches (none) on the concert
 * fixture, for +12–30 % in size. `diff_mode=rectangle` keeps the unchanged area's indices
 * still, which is what lets the encoder pack frames.
 */
private const val SHARED_CHAIN = "[0:v][1:v]paletteuse=dither=sierra2_4a:diff_mode=rectangle[v]"

/**
 * Frames in, an animated GIF out, through the bundled ffmpeg — Skia has no GIF encoder.
 *
 * Measured by `GifEncodeProbe` (2026-11-21) before this was written: the fixture's eight
 * frames came back with a mean error of 0, the synthetic transparent hole intact, delays of
 * 50/100/200 ms and the loop count exact. The palette survives JavaCV because the filter
 * copies it after the indices and the recorder's `av_image_fill_arrays` reads it from
 * there. **The clock is ours**: the filter renumbers pts, so each frame is placed at the sum
 * of the delays before it.
 *
 * With a [palette] every frame shares it, and the encoder's default `gifflags`
 * (offsetting, transdiff) pack each frame down to what changed.
 */
internal class GifWriter(
    target: File,
    size: IntSize,
    private val delaysMs: List<Int>,
    repeatCount: Int?,
    private val palette: GifPalette? = null
) : AutoCloseable {
    private val starts = mutableListOf<Long>()
    private var nextUs = 0L
    private var written = 0
    private var finished = false
    private val input = GifFrameInput(size)

    private val filter = FFmpegFrameFilter(if (palette == null) PER_FRAME_CHAIN else SHARED_CHAIN, size.width, size.height).apply {
        pixelFormat = AV_PIX_FMT_RGBA
        frameRate = GIF_CLOCK
        if (palette != null) {
            videoInputs = 2
            videoFilterArgs = arrayOf(null, palette.filterArgs)
        }
    }

    private val recorder = FFmpegFrameRecorder(target, size.width, size.height, 0).apply {
        format = "gif"
        videoCodecName = "gif"
        pixelFormat = AV_PIX_FMT_PAL8
        frameRate = GIF_CLOCK
        setOption("loop", loopOption(repeatCount))
        setOption("final_delay", (delaysMs.last() / 10).toString())
        // Per-frame palettes and packing corrupt frames: the encoder compares a frame's palette
        // with the *first* frame's only, so a frame whose colours match frame 0 is diffed
        // against an index buffer drawn in a different palette, and the previous frame shows
        // through (red/green/red fixture, 2026-12-01). With one palette the comparison is true.
        if (palette == null) setVideoOption("gifflags", "0")
    }

    init {
        try {
            filter.start()
            recorder.start()
            palette?.frame()?.use { filter.push(1, it, AV_PIX_FMT_RGB32) }
            if (palette != null) filter.push(1, null)
        } catch (failure: Throwable) {
            close()
            throw failure
        }
    }

    fun add(image: Image) {
        val frame = input.fill(image)
        starts += nextUs
        frame.timestamp = nextUs
        nextUs += delaysMs[starts.lastIndex] * 1000L
        filter.push(0, frame, AV_PIX_FMT_RGBA)
        drain()
    }

    /** Every frame that went in has come out; anything else is a broken GIF. */
    fun finish() {
        if (palette != null) filter.push(0, null)
        drain()
        check(written == delaysMs.size) { "the GIF encoder wrote $written of ${delaysMs.size} frames" }
        recorder.stop()
        finished = true
    }

    private fun drain() {
        while (true) {
            val indexed = filter.pullImage() ?: return
            recorder.timestamp = starts[written++]
            recorder.record(indexed, AV_PIX_FMT_PAL8)
        }
    }

    override fun close() {
        runCatching { filter.stop() }
        runCatching { filter.release() }
        if (!finished) runCatching { recorder.stop() }
        runCatching { recorder.release() }
        input.close()
    }
}

/** Skia counts repeats after the first pass (-1 forever); GIF's `loop` counts 0 as forever and -1 as once. */
private fun loopOption(repeatCount: Int?): String = when {
    repeatCount == null || repeatCount < 0 -> "0"
    repeatCount == 0 -> "-1"
    else -> repeatCount.toString()
}
