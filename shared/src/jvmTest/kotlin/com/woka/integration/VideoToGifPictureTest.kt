package com.woka.integration

import androidx.compose.ui.unit.IntSize
import com.woka.core.data.HdrViewMode
import com.woka.core.data.SettingsRepositoryImpl
import com.woka.feature.editor.core.EditDocument
import com.woka.feature.editor.core.EditorToolRegistry
import com.woka.feature.editor.core.GifEncodingOptions
import com.woka.feature.editor.core.GifExportRange
import com.woka.feature.editor.core.GifFrameRate
import com.woka.feature.editor.engine.video.captureGifExportSource
import com.woka.feature.editor.engine.video.render.prepareGif
import com.woka.feature.editor.engine.video.render.publishGif
import com.woka.feature.editor.save.GifPaletteBuilder
import com.woka.feature.editor.save.GifWriter
import com.woka.feature.editor.tools.trim.TrimTool
import com.woka.feature.viewer.image.stillDecoderFor
import com.woka.support.MainDispatcherRule
import com.woka.support.withTempStorageRoot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import org.junit.Rule
import java.io.File
import java.nio.file.Files
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class VideoToGifPictureTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule(UnconfinedTestDispatcher())

    @Test
    fun `HDR maps to SDR and a rotated source uses upright output dimensions`() = withVideos { dir, registry ->
        val plain = File(dir, "plain.mp4").also { writeGifTestVideo(it, turns = 90.0) }
        val pq = File(dir, "pq.mp4").also { writeGifTestVideo(it, turns = 90.0, pq = true) }
        val size = IntSize(36, 64)
        val pixels = listOf(plain, pq).map { file ->
            val source = captureGifExportSource(file, EditDocument(), registry, HdrViewMode.Auto, null) { { emptyList() } }
            assertEquals(IntSize(54, 96), source.displaySize)
            val item = prepareGif(source, GifExportRange(400, 520), GifEncodingOptions(size)) {}
            try {
                assertEquals(size, stillDecoderFor(item.file).nativeSize(item.file, 0))
                readGifFrames(item.file).frames.first().crc
            } finally {
                item.discard()
            }
        }
        assertNotEquals(pixels[0], pixels[1])
    }

    @Test
    fun `a nonzero container origin keeps sample times relative to the source`() = withVideos { dir, registry ->
        val file = File(dir, "offset.ts").also { writeGifTestVideo(it, container = "mpegts") }
        val source = captureGifExportSource(file, EditDocument(), registry, HdrViewMode.Auto, null) { { emptyList() } }
        val item = prepareGif(source, GifExportRange(830, 965), GifEncodingOptions(IntSize(96, 54), GifFrameRate.Fps20)) {}
        try {
            val expected = listOf(8, 8, 9).map { 24 + it * 9 }
            val actual = readGifFrames(item.file).frames.map { it.cornerRed }
            assertEquals(expected.size, actual.size)
            assertTrue(expected.zip(actual).all { (wanted, found) -> abs(wanted - found) <= 5 }, "$expected vs $actual")
        } finally {
            item.discard()
        }
    }

    @Test
    fun `shared and per-frame palettes both decode moving solid colours exactly`() = withVideos { dir, _ ->
        val size = IntSize(48, 32)
        val pictures = List(4) { index ->
            Surface.makeRasterN32Premul(size.width, size.height).use { surface ->
                surface.canvas.clear(0xFFFFFFFF.toInt())
                Paint().use { paint ->
                    paint.color = if (index % 2 == 0) 0xFFFF0000.toInt() else 0xFF00CC00.toInt()
                    surface.canvas.drawRect(Rect.makeXYWH(3f + 5f * index, 8f, 20f, 14f), paint)
                }
                surface.makeImageSnapshot()
            }
        }
        try {
            val palette = GifPaletteBuilder(size, 256).use { builder ->
                pictures.forEach(builder::add)
                builder.finish()
            }
            val back = listOf(null, palette).mapIndexed { index, shared ->
                val target = File(dir, "palette-$index.gif")
                GifWriter(target, size, List(4) { 40 }, -1, shared).use { writer ->
                    pictures.forEach(writer::add)
                    writer.finish()
                }
                readGifFrames(target)
            }
            // Red, green, red, green under the sampled point: the per-frame path once showed green twice.
            back.forEach { gif -> assertEquals(listOf(true, false, true, false), gif.frames.map { it.markedRed > 200 }) }
            assertEquals(back[0].frames.map { it.crc }, back[1].frames.map { it.crc })
            assertEquals(4, back[1].frames.map { it.crc }.distinct().size)
            assertEquals(0, gifColourTables(File(dir, "palette-1.gif")).localTables)
        } finally {
            pictures.forEach { it.close() }
        }
    }

    @Test
    fun `two publishers racing for the same name keep both finished files`() = withVideos { dir, registry ->
        val file = File(dir, "source.mp4").also(::writeGifTestVideo)
        val source = captureGifExportSource(file, EditDocument(), registry, HdrViewMode.Auto, null) { { emptyList() } }
        val options = GifEncodingOptions(IntSize(96, 54))
        val first = prepareGif(source, GifExportRange(100, 200), options) {}
        val second = prepareGif(source, GifExportRange(900, 1_000), options) {}
        try {
            val files = coroutineScope {
                listOf(first, second).map { item ->
                    async(Dispatchers.IO) { publishGif(source, item.file, "Same name") {} }
                }.awaitAll()
            }
            assertEquals(setOf("Same name.gif", "Same name 2.gif"), files.map { it.name }.toSet())
            assertTrue(readGifFrames(files[0]).frames.first().crc != readGifFrames(files[1]).frames.first().crc)
        } finally {
            first.discard()
            second.discard()
        }
    }

    private fun withVideos(block: suspend (File, EditorToolRegistry) -> Unit) = withTempStorageRoot {
        val dir = Files.createTempDirectory("woka-gif-picture").toFile()
        try {
            val registry = EditorToolRegistry(listOf(TrimTool), SettingsRepositoryImpl())
            runBlocking { block(dir, registry) }
        } finally {
            dir.deleteRecursively()
        }
    }
}
