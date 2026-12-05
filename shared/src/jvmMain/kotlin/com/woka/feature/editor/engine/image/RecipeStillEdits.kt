package com.woka.feature.editor.engine.image

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.IntSize
import com.woka.core.ui.image.ImageBitmapCache
import com.woka.core.ui.image.StillCopy
import com.woka.core.ui.image.StillEdits
import com.woka.core.ui.image.copiesAsFileOnly
import com.woka.feature.editor.core.EditorToolRegistry
import com.woka.feature.editor.core.GIF_SPEED_OP
import com.woka.feature.editor.core.gifSpeed
import com.woka.feature.editor.recipe.EditRecipe
import com.woka.feature.editor.save.bakeGif
import com.woka.feature.editor.save.renderAtNativeScale
import com.woka.feature.editor.save.renderStill
import com.woka.feature.viewer.image.stillDecoderFor
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The editor's half of ME-133's seam: a file's recipe, folded over what a reader
 * decoded.
 *
 * **No second render path.** `EditRecipe.documentIn` → [fold] → [renderAtNativeScale], all
 * three exactly as the save and the canvas use them. That is what keeps "what you saw
 * is what the file shows" a property of the design rather than two implementations
 * somebody has to keep in step.
 *
 * **Never throws.** A recipe written by a later build, a tool that has since been
 * removed, a surface that cannot be allocated — every one of them answers with the
 * unedited picture. Refusing to draw a photograph is a far larger harm than drawing it
 * without its edit, which is the line `EditRecipe` and `ExifSplice` already hold.
 */
internal class RecipeStillEdits(
    private val registry: EditorToolRegistry
) : StillEdits {

    /** One decode: the bake's own pixels go to the clipboard; a GIF bakes every frame. */
    override fun copyOf(file: File, frameIndex: Int, directory: File): StillCopy {
        val document = EditRecipe.documentIn(file, frameIndex) ?: return StillCopy(file)
        if (document.isEmpty) return StillCopy(file)
        val size = nativeFrameSize(file, frameIndex)
        val recipe = fold(document, registry, size)
        if (file.copiesAsFileOnly) return StillCopy(bakeGif(file, size, recipe, document.gifSpeed(), directory))
        var picture: ImageBitmap? = null
        val target = renderStill(file, frameIndex, size, recipe, directory, onImage = {
            picture = it.toComposeImageBitmap()
        })
        return StillCopy(target, picture)
    }

    override suspend fun carries(file: File): Boolean =
        withContext(ImageBitmapCache.ioDispatcher) {
            runCatching { EditRecipe.carries(file) }.getOrDefault(false)
        }

    override suspend fun gifSpeed(file: File): Float =
        withContext(ImageBitmapCache.ioDispatcher) { storedBaseIn(file).gifSpeed() }

    /**
     * The payload's keys, and nothing derived from them (ME-157).
     *
     * **Never throws**, exactly as [carries] does not: a truncated or malformed
     * payload must not stop a frame strip from drawing.
     */
    override suspend fun editedFrames(file: File): Set<Int> =
        withContext(ImageBitmapCache.ioDispatcher) {
            runCatching { EditRecipe.read(file)?.frames?.keys.orEmpty() }
                .getOrDefault(emptySet())
        }

    /**
     * **Folded against the file's native size, then scaled to the bitmap** (ME-109).
     *
     * It used to fold against whatever bitmap arrived, and that was right for exactly
     * as long as every operation was scale-free: a rotation of a 400 px cover and of a
     * 6000 px original are the same matrix. A crop is not. Its rect is in **source**
     * pixels, so folded against a grid cover it would cut a region twenty times too
     * large and land nowhere near the picture the editor showed.
     *
     * So the fold happens where the operations are addressed — native — and
     * [scaledBy] moves the finished recipe into the bitmap's coordinates. A reader
     * handed a native bitmap scales by 1.0 and comes back bit-for-bit what it was.
     *
     * The native size is read from the decoder, which answers without decoding
     * anything. When it cannot answer, the bitmap's own size stands in: that is the
     * old behaviour, still correct for the scale-free tools and no worse than
     * refusing to draw.
     *
     * **[frameIndex] is finally read** (ME-126). It has been a parameter since
     * ME-133 and thrown away ever since, because one recipe covered every frame of a
     * file; the payload is keyed now, so this is where a burst's frame 3 gets its
     * own edit and frames 0, 1, 2 and 4 get the file's.
     */
    override fun apply(file: File, frameIndex: Int, decoded: ImageBitmap): ImageBitmap {
        val document = EditRecipe.documentIn(file, frameIndex) ?: return decoded
        if (document.without(GIF_SPEED_OP).isEmpty) return decoded

        return runCatching {
            val drawn = IntSize(decoded.width, decoded.height)
            val native = nativeSizeOf(file, frameIndex) ?: drawn
            val factor = if (native.width > 0) drawn.width.toFloat() / native.width else 1f
            val recipe = fold(document, registry, native).scaledBy(factor)
            renderAtNativeScale(decoded, drawn, recipe).toComposeImageBitmap()
        }.getOrDefault(decoded)
    }

    /**
     * Null rather than throwing: a decoder that cannot measure must not stop a draw.
     *
     * **The last answer is kept** for the same file, length and time: skia measures a GIF by
     * reading all of it, and a GIF played frame by frame asked for every frame (R110-005).
     */
    private fun nativeSizeOf(file: File, frameIndex: Int): IntSize? {
        // Every GIF frame is drawn on one logical screen, so one answer serves them all.
        val frame = if (file.extension.equals("gif", ignoreCase = true)) 0 else frameIndex
        val key = MeasuredKey(file.absolutePath, frame, file.length(), file.lastModified())
        measured?.takeIf { it.first == key }?.let { return it.second }
        val size = runCatching { stillDecoderFor(file).nativeSize(file, frameIndex) }
            .getOrNull()
            ?.takeIf { it.width > 0 && it.height > 0 }
        measured = key to size
        return size
    }

    @Volatile
    private var measured: Pair<MeasuredKey, IntSize?>? = null
}

private data class MeasuredKey(val path: String, val frame: Int, val length: Long, val modified: Long)
