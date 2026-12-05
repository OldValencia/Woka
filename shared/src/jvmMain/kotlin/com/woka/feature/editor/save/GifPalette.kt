package com.woka.feature.editor.save

import androidx.compose.ui.unit.IntSize
import org.bytedeco.ffmpeg.global.avutil.AV_PIX_FMT_RGB32
import org.bytedeco.ffmpeg.global.avutil.AV_PIX_FMT_RGBA
import org.bytedeco.javacv.FFmpegFrameFilter
import org.bytedeco.javacv.Frame
import org.jetbrains.skia.Image
import java.nio.ByteBuffer

/** GIF counts time in hundredths of a second; the filters' clock matches it. */
internal const val GIF_CLOCK = 100.0

/**
 * The one palette every frame of a video GIF shares, as `palettegen` hands it over: a
 * 16 × 16 picture in `AV_PIX_FMT_RGB32`, one entry per pixel.
 *
 * **Why one palette** (ME-296 rework, measured 2026-12-01 on a 30 s concert excerpt): a
 * palette per frame cost ~95 % of the encode — 134 s of 134 at 1280 × 720 / 25 fps — and
 * switches the encoder's frame packing off, because ffmpeg's GIF encoder crops and
 * diffs frames only while the palette stays the same. One palette is ~3× faster, and on
 * calm footage the packing then shrinks the file 3.7×.
 */
internal class GifPalette(private val bytes: ByteArray, private val stride: Int) {
    /** Buffer-source arguments for the palette input of `paletteuse`. */
    val filterArgs: String =
        "video_size=${SIDE}x$SIDE:pix_fmt=$AV_PIX_FMT_RGB32:time_base=1/${GIF_CLOCK.toInt()}:pixel_aspect=1/1"

    /** A fresh frame holding the palette; the caller closes it. */
    fun frame(): Frame = Frame(SIDE, SIDE, Frame.DEPTH_UBYTE, 4, stride).also {
        val buffer = it.image[0] as ByteBuffer
        buffer.rewind()
        buffer.put(bytes, 0, minOf(bytes.size, buffer.capacity()))
        buffer.rewind()
    }

    companion object {
        const val SIDE = 16
    }
}

/**
 * Pass one of a video GIF: every frame through `palettegen`, which only counts colours —
 * nothing is buffered, so memory stays at one frame however long the GIF is. The palette
 * comes out when the input ends ([finish]).
 */
internal class GifPaletteBuilder(size: IntSize, colours: Int) : AutoCloseable {
    private val input = GifFrameInput(size)
    private val filter = FFmpegFrameFilter(
        "palettegen=stats_mode=full:max_colors=$colours:reserve_transparent=0",
        size.width, size.height
    ).apply {
        pixelFormat = AV_PIX_FMT_RGBA
        frameRate = GIF_CLOCK
    }

    init {
        try {
            filter.start()
        } catch (failure: Throwable) {
            close()
            throw failure
        }
    }

    fun add(image: Image) {
        filter.push(input.fill(image), AV_PIX_FMT_RGBA)
    }

    fun finish(): GifPalette {
        filter.push(null)
        val frame = checkNotNull(filter.pullImage()) { "the GIF palette could not be built" }
        check(frame.imageWidth == GifPalette.SIDE && frame.imageHeight == GifPalette.SIDE) {
            "unexpected palette size ${frame.imageWidth}×${frame.imageHeight}"
        }
        val bytes = ByteArray(frame.imageStride * frame.imageHeight)
        (frame.image[0] as ByteBuffer).duplicate().apply { rewind() }.get(bytes)
        return GifPalette(bytes, frame.imageStride)
    }

    override fun close() {
        runCatching { filter.stop() }
        runCatching { filter.release() }
        input.close()
    }
}
