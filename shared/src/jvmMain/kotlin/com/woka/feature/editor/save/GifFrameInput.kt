package com.woka.feature.editor.save

import androidx.compose.ui.unit.IntSize
import org.bytedeco.javacv.Frame
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import java.nio.ByteBuffer

/**
 * One reusable RGBA frame for the GIF filters: a drawn Skia image read back as straight
 * alpha, because a palette entry is a colour and premultiplied edges would darken it.
 * Shared by the palette pass and [GifWriter], so both see exactly the same pixels.
 */
internal class GifFrameInput(size: IntSize) : AutoCloseable {
    private val width = size.width
    private val height = size.height

    val frame = Frame(width, height, Frame.DEPTH_UBYTE, 4, width * 4)

    // `also`, not `apply`: inside `apply` the names `width` and `height` are the empty bitmap's own.
    private val pixels = Bitmap().also {
        it.allocPixels(ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.PREMUL))
    }

    private val straight = ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL)

    /** [image] copied into [frame]; the caller still owns and closes the image. */
    fun fill(image: Image): Frame {
        check(image.readPixels(pixels, 0, 0)) { "the frame could not be drawn for the GIF" }
        val bytes = pixels.readPixels(straight, straight.minRowBytes, 0, 0)
            ?: error("the frame could not be read back")
        val buffer = frame.image[0] as ByteBuffer
        buffer.rewind()
        buffer.put(bytes, 0, minOf(bytes.size, buffer.capacity()))
        buffer.rewind()
        return frame
    }

    override fun close() {
        frame.close()
        pixels.close()
    }
}
