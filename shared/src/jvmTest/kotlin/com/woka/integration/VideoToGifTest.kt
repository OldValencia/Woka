package com.woka.integration

import androidx.compose.ui.unit.IntSize
import com.woka.core.data.HdrViewMode
import com.woka.core.data.SettingsRepositoryImpl
import com.woka.feature.editor.core.EditDocument
import com.woka.feature.editor.core.EditorToolRegistry
import com.woka.feature.editor.core.GifEncodingOptions
import com.woka.feature.editor.core.GifExportRange
import com.woka.feature.editor.core.GifFrameRate
import com.woka.feature.editor.core.ParamSet
import com.woka.feature.editor.core.TimeWindow
import com.woka.feature.editor.core.ToolOp
import com.woka.feature.editor.engine.video.captureGifExportSource
import com.woka.feature.editor.engine.video.render.prepareGif
import com.woka.feature.editor.engine.video.render.publishGif
import com.woka.feature.editor.tools.markup.MarkupPoint
import com.woka.feature.editor.tools.markup.MarkupShape
import com.woka.feature.editor.tools.markup.MarkupTool
import com.woka.feature.editor.tools.trim.TrimClip
import com.woka.feature.editor.tools.trim.TrimTool
import com.woka.feature.viewer.image.stillDecoderFor
import com.woka.support.MainDispatcherRule
import com.woka.support.withTempStorageRoot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Rule
import java.io.File
import java.nio.file.Files
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class VideoToGifTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule(UnconfinedTestDispatcher())

    @Test
    fun `a range follows reordered clips speed and timed markup with exact encoded delays`() = onVideo { file, registry ->
        val clips = listOf(
            TrimClip("later", 1_250, 1_650, speed = 2f),
            TrimClip("hold", 350, 350, key = 1, holdMs = 180),
            TrimClip("earlier", 110, 600, key = 2)
        )
        val box = MarkupShape.Rectangle("box", 0xFFFF0000, 12f, MarkupPoint(20f, 16f), MarkupPoint(66f, 37f))
        val markup = ToolOp(MarkupTool.manifest.id, ParamSet()
            .with(MarkupTool.Shapes, listOf(box))
            .with(MarkupTool.Windows, mapOf("box" to TimeWindow(atMs = 225, holdMs = 100))))
        val source = captureGifExportSource(
            file, EditDocument(listOf(TrimTool.opFor(clips), markup)), registry, HdrViewMode.Auto, null
        ) { { emptyList() } }
        val prepared = prepareGif(source, GifExportRange(30, 517), GifEncodingOptions(IntSize(96, 54), GifFrameRate.Fps20, loop = false)) {}
        try {
            assertEquals(prepared.file.length(), prepared.length)
            val collision = File(file.parentFile, "Loop.gif").apply { writeText("existing") }
            val saved = publishGif(source, prepared.file, "Loop.gif") {}
            assertEquals("Loop 2.gif", saved.name)
            assertEquals("existing", collision.readText())
            assertContentEquals(prepared.file.readBytes(), saved.readBytes())

            val decoder = stillDecoderFor(saved)
            assertEquals(IntSize(96, 54), decoder.nativeSize(saved, 0))
            val frames = decoder.frameSet(saved)
            assertEquals(0, frames.repeatCount)
            assertEquals(List(9) { 50 } + 40, frames.frames.map { it.durationMs })

            val read = readGifFrames(saved)
            assertFalse(read.hasAudio)
            val reds = read.frames.map { it.cornerRed }
            val expected = listOf(13, 14, 15, 16, 3, 3, 3, 1, 1, 2).map { 24 + it * 9 }
            assertTrue(expected.zip(reds).all { (wanted, found) -> abs(wanted - found) <= 5 }, "$expected vs $reds")
            assertTrue(read.frames[4].markedRed > 220)
            assertTrue(read.frames[5].markedRed > 220)
            assertTrue(read.frames[6].markedRed < 90)
        } finally {
            prepared.discard()
        }
        assertFalse(prepared.file.exists())
    }

    @Test
    fun `every frame shares one palette and a static hold packs to almost nothing`() = onVideo { file, registry ->
        val document = EditDocument(listOf(TrimTool.opFor(listOf(TrimClip("freeze", 400, 400, holdMs = 600)))))
        val source = captureGifExportSource(file, document, registry, HdrViewMode.Auto, null) { { emptyList() } }
        val options = GifEncodingOptions(IntSize(96, 54))
        val one = prepareGif(source, GifExportRange(0, 66), options) {}
        val nine = prepareGif(source, GifExportRange(0, 600), options) {}
        try {
            val tables = gifColourTables(nine.file)
            assertEquals(GifColourTables(global = true, localTables = 0, images = 9), tables)
            val frames = readGifFrames(nine.file).frames
            assertEquals(1, frames.map { it.crc }.distinct().size)
            assertEquals(readGifFrames(one.file).frames.single().crc, frames.first().crc)
            // Eight repeats of a picture cost less than the picture itself once the encoder packs them.
            assertTrue(nine.length < one.length * 2, "${nine.length} vs ${one.length}")
        } finally {
            one.discard()
            nine.discard()
        }
    }

    @Test
    fun `cancellation and a changed source leave no published GIF`() = onVideo { file, registry ->
        val source = captureGifExportSource(file, EditDocument(), registry, HdrViewMode.Auto, null) { { emptyList() } }
        val range = GifExportRange(200, 600)
        val options = GifEncodingOptions(IntSize(96, 54))
        assertFailsWith<CancellationException> {
            prepareGif(source, range, options) { throw CancellationException("Cancelled during encode") }
        }
        assertEquals(listOf(file.name), file.parentFile.list()?.toList())
        val ready = prepareGif(source, range, options) {}
        try {
            file.appendBytes(byteArrayOf(0))
            assertFailsWith<IllegalStateException> { publishGif(source, ready.file, "changed") {} }
            assertFalse(File(file.parentFile, "changed.gif").exists())
        } finally {
            ready.discard()
        }
        assertEquals(listOf(file.name), file.parentFile.list()?.toList())
    }

    private fun onVideo(block: suspend (File, EditorToolRegistry) -> Unit) = withTempStorageRoot {
        val dir = Files.createTempDirectory("woka-video-to-gif").toFile()
        try {
            val file = File(dir, "Timeline.mp4")
            writeGifTestVideo(file)
            val registry = EditorToolRegistry(listOf(TrimTool, MarkupTool), SettingsRepositoryImpl())
            runBlocking { block(file, registry) }
        } finally {
            dir.deleteRecursively()
        }
    }
}
