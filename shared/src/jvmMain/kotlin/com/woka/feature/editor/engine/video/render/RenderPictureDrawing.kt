package com.woka.feature.editor.engine.video.render

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.unit.IntSize
import com.woka.core.data.StillColorInfo
import com.woka.core.data.TransferKind
import com.woka.feature.editor.engine.image.RasterRecipe
import com.woka.feature.editor.engine.video.hdrStageFor
import com.woka.feature.editor.save.renderAtNativeScale
import com.woka.feature.viewer.video.engine.decode.toComposeBitmap
import org.bytedeco.javacv.Frame
import org.jetbrains.skia.Image

/** Draws the same picture recipe for video, GIF export and GIF range preview. */
internal class RenderPictureDrawing(
    private val sourceSize: IntSize,
    private val recipe: RasterRecipe,
    private val colour: StillColorInfo?
) {
    private var staged = recipe.copy(source = hdrStageFor(colour))
    private var stagedPeak: Float? = null

    fun draw(frame: Frame, scenePeak: Float?, atMs: Long): Image {
        val bitmap = frame.toComposeBitmap()
        return bitmap.asSkiaBitmap().use {
            draw(bitmap, scenePeak, atMs)
        }
    }

    fun draw(bitmap: ImageBitmap, scenePeak: Float?, atMs: Long): Image =
        renderAtNativeScale(bitmap, sourceSize, stagedFor(scenePeak).copy(atMs = atMs))

    private fun stagedFor(peak: Float?): RasterRecipe {
        val scene = colour ?: return staged
        if (scene.transfer != TransferKind.PQ || peak == stagedPeak) return staged
        stagedPeak = peak
        staged = recipe.copy(source = hdrStageFor(scene.copy(whitePoint = peak ?: scene.whitePoint)))
        return staged
    }
}
