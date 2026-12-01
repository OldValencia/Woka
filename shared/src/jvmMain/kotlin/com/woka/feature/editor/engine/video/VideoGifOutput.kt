package com.woka.feature.editor.engine.video

import androidx.compose.ui.unit.IntSize
import com.woka.core.data.HdrViewMode
import com.woka.core.data.StillColorInfo
import com.woka.core.data.applyTo
import com.woka.feature.editor.core.EditDocument
import com.woka.feature.editor.core.EditLayers
import com.woka.feature.editor.core.EditorToolRegistry
import com.woka.feature.editor.core.ToolOp
import com.woka.feature.editor.engine.video.render.closeGifDecoder
import com.woka.feature.editor.engine.video.render.declaredColour
import com.woka.feature.editor.engine.video.render.gifVideoGrabber
import com.woka.feature.editor.engine.video.render.sweepGifScratch
import com.woka.feature.editor.save.SourceStamp
import com.woka.feature.editor.tools.trim.TrimClip
import com.woka.feature.editor.tools.trim.TrimTool
import com.woka.feature.editor.tools.trim.totalMs
import com.woka.feature.editor.tools.trim.wholeSource
import com.woka.feature.viewer.video.engine.probe.clockwiseTurns
import com.woka.feature.viewer.video.engine.probe.toColour
import com.woka.feature.viewer.video.engine.sync.lengthMs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

internal interface VideoGifOutput {
    suspend fun captureGifSource(layers: EditLayers, mode: HdrViewMode): GifExportSource
}

internal data class GifExportSource(
    val file: File,
    val stamp: SourceStamp,
    val document: EditDocument,
    val looks: Map<Int, List<ToolOp>>,
    val registry: EditorToolRegistry,
    val sourceSize: IntSize,
    val sourceMs: Long,
    val clips: List<TrimClip>,
    val stream: Int,
    val turns: Int,
    val colour: StillColorInfo
) {
    val resultMs: Long get() = clips.totalMs()

    val displaySize: IntSize
        get() = displaySizeOf(previewFold(document, registry, sourceSize).outputSize)

    fun displaySizeOf(size: IntSize): IntSize =
        if (turns % 2 == 0) size else IntSize(size.height, size.width)

    fun checkSource() {
        check(stamp.matches(file)) { "The source video changed. Reopen the editor and try again." }
    }
}

internal suspend fun captureGifExportSource(
    file: File,
    document: EditDocument,
    registry: EditorToolRegistry,
    mode: HdrViewMode,
    stream: Int?,
    loadLooks: () -> (Int) -> List<ToolOp>
): GifExportSource = withContext(Dispatchers.IO) {
    val stamp = SourceStamp.of(file)
    file.absoluteFile.parentFile?.let(::sweepGifScratch)
    val grabber = gifVideoGrabber(file, stream)
    try {
        grabber.start()
        check(grabber.hasVideo()) { "The source has no video track." }
        val sourceMs = grabber.lengthMs(file)
        check(sourceMs > 0) { "The source video duration is unavailable." }
        val clips = TrimTool.clipsIn(document) ?: wholeSource(sourceMs)
        check(clips.totalMs() > 0) { "The edited timeline is empty." }
        val looks = loadLooks()
        GifExportSource(
            file, stamp, document, clips.map { it.key }.distinct().associateWith(looks),
            registry, IntSize(grabber.imageWidth, grabber.imageHeight), sourceMs, clips,
            grabber.videoStream, grabber.clockwiseTurns, mode.applyTo(declaredColour(grabber).toColour())
        ).also { it.checkSource() }
    } finally {
        grabber.closeGifDecoder()
    }
}
