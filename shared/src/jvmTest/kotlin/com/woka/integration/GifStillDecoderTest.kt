package com.woka.integration

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.unit.IntSize
import com.woka.feature.editor.save.GifWriter
import com.woka.feature.viewer.image.GifStillDecoder
import com.woka.feature.viewer.image.SkiaFrameDecoder
import com.woka.feature.viewer.image.stillDecoderFor
import com.woka.fixtures.ANIM_GIF
import com.woka.fixtures.SampleMedia
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Surface
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** The GIF decoder that never holds the file (R110-005) answers what skia answered. */
class GifStillDecoderTest {
    @Test
    fun `size frames delays loops and pixels match skia on the sample and on written GIFs`() {
        val dir = Files.createTempDirectory("woka-gif-decoder").toFile()
        try {
            val files = listOf(
                SampleMedia.file(ANIM_GIF),
                File(dir, "forever.gif").also { write(it, repeatCount = -1, delays = listOf(40, 70, 120)) },
                File(dir, "once.gif").also { write(it, repeatCount = 0, delays = listOf(100, 100)) },
                File(dir, "still.gif").also { write(it, repeatCount = -1, delays = listOf(100)) }
            )
            files.forEach { file ->
                assertSame(GifStillDecoder, stillDecoderFor(file))
                assertEquals(SkiaFrameDecoder.nativeSize(file, 0), GifStillDecoder.nativeSize(file, 0), file.name)
                val set = GifStillDecoder.frameSet(file)
                assertEquals(SkiaFrameDecoder.frameSet(file), set, file.name)
                assertEquals(set.frames.size > 1, GifStillDecoder.isAnimated(file), file.name)
                for (index in listOf(0, set.frames.lastIndex.coerceAtLeast(0))) {
                    assertContentEquals(
                        pixels(SkiaFrameDecoder.frame(file, index)), pixels(GifStillDecoder.frame(file, index)), "${file.name} $index"
                    )
                }
            }
            assertTrue(GifStillDecoder.isAnimated(files[1]))
            assertFalse(GifStillDecoder.isAnimated(files[3]))
        } finally {
            dir.deleteRecursively()
        }
    }

    private fun write(target: File, repeatCount: Int, delays: List<Int>) {
        val size = IntSize(24, 16)
        GifWriter(target, size, delays, repeatCount).use { writer ->
            delays.indices.forEach { index ->
                Surface.makeRasterN32Premul(size.width, size.height).use { surface ->
                    surface.canvas.clear(if (index % 2 == 0) 0xFF2266AA.toInt() else 0xFFCC4411.toInt())
                    surface.makeImageSnapshot().use(writer::add)
                }
            }
            writer.finish()
        }
    }

    private fun pixels(bitmap: ImageBitmap): ByteArray {
        val skia = bitmap.asSkiaBitmap()
        val info = ImageInfo(skia.width, skia.height, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL)
        return checkNotNull(skia.readPixels(info, info.minRowBytes, 0, 0))
    }
}
