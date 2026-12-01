package com.woka.feature.editor.engine.video.render

import androidx.compose.ui.unit.IntSize
import com.woka.feature.editor.core.EditDocument
import com.woka.feature.editor.core.GifEncodingOptions
import com.woka.feature.editor.core.GifExportRange
import com.woka.feature.editor.core.GifSample
import com.woka.feature.editor.core.gifSampleSchedule
import com.woka.feature.editor.engine.image.fold
import com.woka.feature.editor.engine.video.GifExportSource
import com.woka.feature.editor.save.GifPaletteBuilder
import com.woka.feature.editor.save.GifWriter
import com.woka.feature.editor.tools.resize.ResizeTool
import com.woka.feature.editor.tools.resize.SizeLimits
import com.woka.feature.editor.tools.resize.sizedFor
import com.woka.feature.editor.tools.trim.atTimeline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image
import java.io.File
import java.nio.file.Files
import kotlin.math.roundToInt

internal data class PreparedGif(
    val file: File,
    val length: Long,
    val samples: List<GifSample>
) {
    val reader = Mutex()

    fun discard() {
        file.delete()
    }
}

/** How far an encode is, and — once the second pass has written enough — the size it is heading for. */
internal data class GifProgress(val fraction: Float, val projectedBytes: Long? = null)

/**
 * Pass one counts colours into one palette, pass two maps every frame onto it. Both decode
 * the range: on the concert fixture decode and drawing took 1.6 s of 30 s at 1280 × 720,
 * so a second walk is cheaper than holding a single frame more than needed.
 */
internal suspend fun prepareGif(
    source: GifExportSource,
    range: GifExportRange,
    options: GifEncodingOptions,
    progress: (GifProgress) -> Unit
): PreparedGif {
    var scratch: File? = null
    try {
        return withContext(Dispatchers.IO) {
            require(range.fits(source.resultMs)) { "Select up to 30 seconds within the edited video." }
            require(SizeLimits.Video.accepts(options.size)) { SizeLimits.Video.error }
            source.checkSource()
            val samples = gifSampleSchedule(range, options.rate)
            val target = createGifScratch(source.file.absoluteFile.parentFile).also { scratch = it }
            val checkActive = { coroutineContext.ensureActive() }
            val palette = GifPaletteBuilder(options.size, options.colours.count).use { builder ->
                withGifPictures(source, options.size, checkActive) { draw ->
                    samples.forEachIndexed { index, sample ->
                        checkActive()
                        draw(sample.atMs).use(builder::add)
                        progress(GifProgress(PALETTE_SHARE * (index + 1) / samples.size))
                    }
                }
                builder.finish()
            }
            val delays = samples.map { it.delayMs }
            withGifPictures(source, options.size, checkActive) { draw ->
                GifWriter(target, options.size, delays, if (options.loop) -1 else 0, palette).use { writer ->
                    samples.forEachIndexed { index, sample ->
                        checkActive()
                        draw(sample.atMs).use(writer::add)
                        val done = (index + 1f) / samples.size
                        progress(GifProgress(PALETTE_SHARE + (1 - PALETTE_SHARE) * done, projection(target, done)))
                    }
                    writer.finish()
                }
            }
            checkActive()
            source.checkSource()
            PreparedGif(target, Files.size(target.toPath()), samples)
        }
    } catch (failure: Throwable) {
        scratch?.delete()
        throw failure
    }
}

/** The palette pass's share of the time, measured on the concert fixture (2 s of ~8 s at 640 / 15). */
private const val PALETTE_SHARE = 0.25f

/** Written bytes scaled to the whole pass, once a tenth is written; the start is all header and noise. */
private fun projection(target: File, done: Float): Long? =
    if (done < 0.1f) null else (target.length() / done).toLong()

internal suspend fun <T> withGifPictures(
    source: GifExportSource,
    size: IntSize,
    checkActive: () -> Unit,
    preview: Boolean = false,
    block: suspend ((Long) -> Image) -> T
): T {
    val grabber = gifVideoGrabber(source.file, source.stream).apply {
        if (preview) {
            val edited = source.displaySize
            val scale = maxOf(size.width / edited.width.toDouble(), size.height / edited.height.toDouble()).coerceAtMost(1.0)
            imageWidth = (source.sourceSize.width * scale).roundToInt().coerceAtLeast(1)
            imageHeight = (source.sourceSize.height * scale).roundToInt().coerceAtLeast(1)
            setVideoOption("threads", "2")
        }
    }
    try {
        grabber.start()
        val encodedSize = source.displaySizeOf(size)
        val pictures = mutableMapOf<Int, RenderPictureDrawing>()
        GifFrameCursor(grabber, checkActive).use { cursor ->
            return block { atMs ->
                val position = checkNotNull(source.clips.atTimeline(atMs.coerceIn(0, source.resultMs - 1)))
                val key = source.clips[position.index].key
                val drawing = pictures.getOrPut(key) {
                    val look = source.looks[key].orEmpty().filterNot { it.toolId == ResizeTool.manifest.id }
                    val document = EditDocument(source.document.ops + look).sizedFor(encodedSize)
                    RenderPictureDrawing(source.sourceSize, fold(document, source.registry, source.sourceSize), source.colour)
                }
                val frame = cursor.picture(position.index, position.sourceMs)
                val drawn = drawing.draw(frame, cursor.scenePeak, atMs)
                if (source.turns == 0) drawn else drawn.use { it.turnedClockwise(source.turns) }
            }
        }
    } finally {
        grabber.closeGifDecoder()
    }
}
