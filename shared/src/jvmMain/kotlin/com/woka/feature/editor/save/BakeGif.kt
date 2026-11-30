package com.woka.feature.editor.save

import androidx.compose.ui.unit.IntSize
import com.woka.core.data.withGifTiming
import com.woka.feature.editor.engine.image.RasterRecipe
import com.woka.feature.editor.engine.video.render.renderTargetBeside
import com.woka.feature.viewer.image.displayable
import com.woka.feature.viewer.image.forwardFrames
import com.woka.feature.viewer.image.stillDecoderFor
import java.io.File
import java.nio.file.Files

/**
 * Every frame of a GIF through one recipe, written beside the source or in the clipboard's
 * [directory].
 *
 * One recipe for all frames: an animation takes no per-frame edit
 * (`EditorFrames.allowsPerFrame`), so every frame comes out at the same size. Each frame is
 * drawn by [renderAtNativeScale], the render the canvas and the photo save use, and the
 * frames are walked forward once (`forwardFrames`) — one frame in memory at a time.
 */
internal fun bakeGif(
    source: File,
    sourceSize: IntSize,
    recipe: RasterRecipe,
    speed: Float,
    directory: File? = null,
    checkActive: () -> Unit = {}
): File {
    val stamp = SourceStamp.of(source)
    val set = stillDecoderFor(source).frameSet(source)
    val delays = set.frames.withGifTiming(speed).map { checkNotNull(it.durationMs) }
    val folder = directory ?: source.absoluteFile.parentFile
    checkActive()
    val scratch = Files.createTempFile(folder.toPath(), ".woka-gif-", ".tmp").toFile()
    try {
        GifWriter(scratch, recipe.outputSize, delays, set.repeatCount).use { writer ->
            forwardFrames(source) { _, frame ->
                checkActive()
                renderAtNativeScale(displayable(source, frame), sourceSize, recipe).use(writer::add)
            }
            writer.finish()
        }
        checkActive()
        check(stamp.matches(source)) { "${source.name} changed while it was being copied" }
        val target = directory?.let { File(it, "${source.nameWithoutExtension}.gif") }
            ?: renderTargetBeside(source, "gif")
        Files.move(scratch.toPath(), target.toPath())
        return target
    } finally {
        scratch.delete()
    }
}
