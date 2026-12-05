package com.woka.probe

import androidx.compose.ui.unit.IntSize
import com.woka.core.data.HdrViewMode
import com.woka.core.data.SettingsRepositoryImpl
import com.woka.feature.editor.core.EditDocument
import com.woka.feature.editor.core.EditorToolRegistry
import com.woka.feature.editor.core.GifEncodingOptions
import com.woka.feature.editor.core.GifExportRange
import com.woka.feature.editor.engine.video.captureGifExportSource
import com.woka.feature.editor.engine.video.render.prepareGif
import com.woka.feature.editor.engine.video.render.publishGif
import com.woka.feature.editor.engine.video.render.withGifPictures
import com.woka.feature.editor.tools.trim.TrimTool
import com.woka.support.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.bytedeco.javacpp.Pointer
import org.junit.Rule
import java.io.File
import kotlin.system.measureTimeMillis
import kotlin.test.Test

/** ME-296 measurements using the local 4K fixture in .gradle/me296-probe/source.mp4. */
@OptIn(ExperimentalCoroutinesApi::class)
class GifExportPerformanceProbe {
    @get:Rule
    val mainDispatcher = MainDispatcherRule(UnconfinedTestDispatcher())

    @Test
    fun `measure first scrub and thirty seconds of GIF encoding`() {
        val file = File("../.gradle/me296-probe/source.mp4").absoluteFile
        if (!file.isFile) {
            println("ME-296 probe fixture unavailable at ${file.path}")
            return
        }
        runBlocking {
            val registry = EditorToolRegistry(listOf(TrimTool), SettingsRepositoryImpl())
            val source = captureGifExportSource(file, EditDocument(), registry, HdrViewMode.Auto, null) { { emptyList() } }
            val size = IntSize(640, 360)
            val range = GifExportRange(2_000, 32_000)
            val scrub = measureTimeMillis {
                withGifPictures(source, size, {}, preview = true) { draw -> draw(range.startMs).close() }
            }
            val base = Pointer.physicalBytes()
            var peak = base
            val start = System.nanoTime()
            val item = prepareGif(source, range, GifEncodingOptions(size)) { peak = maxOf(peak, Pointer.physicalBytes()) }
            try {
                val elapsed = (System.nanoTime() - start) / 1_000_000
                val target = publishGif(source, item.file, "Woka export probe") {}
                println("ME-296 source=${source.sourceSize} scrubMs=$scrub encodeMs=$elapsed " +
                    "baselineMiB=${base / 1048576} peakSampledMiB=${peak / 1048576} frames=${item.samples.size} bytes=${item.length}")
                println("ME-296 output=${target.canonicalPath}")
            } finally {
                item.discard()
            }
        }
    }
}
