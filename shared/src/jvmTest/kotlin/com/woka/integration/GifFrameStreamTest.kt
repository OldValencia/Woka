package com.woka.integration

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.unit.IntSize
import com.woka.feature.editor.save.GifPaletteBuilder
import com.woka.feature.editor.save.GifWriter
import com.woka.feature.viewer.image.GifFrameStream
import com.woka.feature.viewer.image.SkiaFrameDecoder
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

/** The viewer's GIF playback decode (R110-005) against skia's still decode, frame for frame. */
class GifFrameStreamTest {
    @Test
    fun `frames read forward backward and twice match the still decode`() {
        val dir = Files.createTempDirectory("woka-gif-stream").toFile()
        try {
            val file = File(dir, "moving.gif").also(::writeMovingGif)
            GifFrameStream(file).use { stream ->
                for (index in listOf(0, 1, 2, 7, 11, 3, 3, 0)) {
                    assertContentEquals(pixels(SkiaFrameDecoder.frame(file, index)), pixels(stream.frameAt(index)!!), "frame $index")
                }
                val held = stream.frameAt(5)
                assertSame(held, stream.frameAt(5))
                assertNull(stream.frameAt(12))
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    private fun pixels(bitmap: ImageBitmap): ByteArray {
        val skia = bitmap.asSkiaBitmap()
        val info = ImageInfo(skia.width, skia.height, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL)
        return checkNotNull(skia.readPixels(info, info.minRowBytes, 0, 0))
    }

    /** Twelve frames of a square crossing a gradient-free field, through the video GIF path. */
    private fun writeMovingGif(target: File) {
        val size = IntSize(40, 24)
        val pictures = List(12) { index ->
            Surface.makeRasterN32Premul(size.width, size.height).use { surface ->
                surface.canvas.clear(0xFF203040.toInt())
                Paint().use { paint ->
                    paint.color = if (index % 3 == 0) 0xFFFFCC00.toInt() else 0xFF30C0FF.toInt()
                    surface.canvas.drawRect(Rect.makeXYWH(2f + 2.5f * index, 6f, 9f, 9f), paint)
                }
                surface.makeImageSnapshot()
            }
        }
        try {
            val palette = GifPaletteBuilder(size, 64).use { builder ->
                pictures.forEach(builder::add)
                builder.finish()
            }
            GifWriter(target, size, List(12) { 60 }, -1, palette).use { writer ->
                pictures.forEach(writer::add)
                writer.finish()
            }
        } finally {
            pictures.forEach { it.close() }
        }
    }
}
