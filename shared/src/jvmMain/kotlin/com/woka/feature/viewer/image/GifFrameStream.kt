package com.woka.feature.viewer.image

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntSize
import com.woka.feature.viewer.video.engine.decode.toComposeBitmap
import org.bytedeco.ffmpeg.global.avutil.AV_PIX_FMT_RGBA
import org.bytedeco.javacv.FFmpegFrameGrabber
import org.jetbrains.skia.ColorAlphaType
import java.io.File

/**
 * A GIF's frames in order, decoded from disk by ffmpeg's demuxer: what playing one needs.
 *
 * **Why not skia** (R110-005, 2026-12-01). [SkiaFrameDecoder.frame] reads the whole file
 * onto the heap and rebuilds a frame's chain from the start on every call, so a frame costs
 * as much as all frames before it. A long GIF that outgrew the frame cache played that way
 * forever: each tick of the clock started a decode the next tick abandoned, and the viewer
 * sat on its blurred preview. Here one decoder walks forward once and holds one frame.
 * ffmpeg's composited frames matched skia's to the pixel on every fixture compared.
 *
 * Only forward: a frame behind the last one reopens the file. Not thread-safe — one owner.
 * [size] scales on the decoder's side, for a preview that never needs the native pixels.
 */
internal class GifFrameStream(private val file: File, private val size: IntSize? = null) : AutoCloseable {
    private var grabber: FFmpegFrameGrabber? = null
    private var held: ImageBitmap? = null

    /** The frame [frameAt] last decoded; -1 before the first. */
    var index = -1
        private set

    /**
     * Frame [target], decoding forward to it. Frames passed over are decoded, as a GIF needs,
     * but never converted. Null past the last frame.
     */
    fun frameAt(target: Int): ImageBitmap? {
        if (target < index || grabber == null) reopen()
        if (target == index) return held
        val decoder = checkNotNull(grabber)
        while (index < target - 1) {
            // Decoded, since a GIF frame is drawn over the last, but not converted to RGBA.
            decoder.grabFrame(false, true, false, false, false) ?: return null
            index++
        }
        val frame = decoder.grabImage() ?: return null
        index++
        return frame.toComposeBitmap(ColorAlphaType.UNPREMUL).also { held = it }
    }

    private fun reopen() {
        close()
        val opened = FFmpegFrameGrabber(file).apply {
            format = "gif"
            setOption("ignore_loop", "1")
            pixelFormat = AV_PIX_FMT_RGBA
            size?.let {
                imageWidth = it.width
                imageHeight = it.height
            }
        }
        try {
            opened.start()
        } catch (failure: Throwable) {
            opened.release()
            throw failure
        }
        grabber = opened
    }

    override fun close() {
        val open = grabber ?: return
        grabber = null
        held = null
        index = -1
        try {
            open.stop()
        } finally {
            open.release()
        }
    }
}
